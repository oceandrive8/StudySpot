package com.studyspot.reservation.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.fail;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;

import com.studyspot.common.error.ConflictException;
import com.studyspot.common.event.PenaltyCheckFailed;
import com.studyspot.common.event.PenaltyCheckPassed;
import com.studyspot.common.event.Topics;
import com.studyspot.reservation.application.ReservationService;
import com.studyspot.reservation.domain.Reservation;
import com.studyspot.reservation.domain.ReservationStatus;
import com.studyspot.reservation.domain.TimeRange;
import com.studyspot.reservation.persistence.ReservationRepository;
import com.studyspot.reservation.room.RoomDetails;
import com.studyspot.reservation.room.RoomGateway;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;

@SpringBootTest
@TestPropertySource(properties = "studyspot.jwt.secret=01234567890123456789012345678901")
class ReservationKafkaFlowIT {

    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");
    static final KafkaContainer kafka = new KafkaContainer("apache/kafka:4.0.0");

    static {
        postgres.start();
        kafka.start();
    }

    @DynamicPropertySource
    static void containerProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.kafka.bootstrap-servers", kafka::getBootstrapServers);
    }

    @MockitoBean
    RoomGateway roomGateway;

    @Autowired
    ReservationService service;

    @Autowired
    ReservationRepository repository;

    @Autowired
    KafkaTemplate<String, Object> template;

    @BeforeEach
    void activeRoom() {
        when(roomGateway.getRoom(anyLong())).thenReturn(
                new RoomDetails(2L, "Room 1.02 Group", 6, true, LocalTime.of(8, 0), LocalTime.of(22, 0)));
    }

    @Test
    void createPublishesReservationRequestedAfterCommit() {
        Reservation reservation = book(2L, 24);

        ConsumerRecord<String, String> record =
                awaitRecord(Topics.RESERVATION_EVENTS, key(reservation), "ReservationRequested");

        assertThat(record.value()).contains(reservation.getUserId().toString());
    }

    @Test
    void penaltyCheckPassedConfirmsReservation() {
        Reservation reservation = book(2L, 30);

        template.send(Topics.PENALTY_EVENTS, key(reservation),
                PenaltyCheckPassed.of(reservation.getId(), reservation.getUserId()));

        awaitStatus(reservation.getId(), ReservationStatus.CONFIRMED);
    }

    @Test
    void penaltyCheckFailedCancelsReservationAndPublishesCompensation() {
        Reservation reservation = book(2L, 36);

        template.send(Topics.PENALTY_EVENTS, key(reservation),
                PenaltyCheckFailed.of(reservation.getId(), reservation.getUserId(), "Student is blocked"));

        awaitStatus(reservation.getId(), ReservationStatus.CANCELLED);
        ConsumerRecord<String, String> record =
                awaitRecord(Topics.RESERVATION_EVENTS, key(reservation), "ReservationCancelled");
        assertThat(record.value()).contains("Student is blocked");
    }

    @Test
    void malformedPenaltyEventGoesToDeadLetterTopic() throws Exception {
        Map<String, Object> props = Map.of(
                ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, kafka.getBootstrapServers(),
                ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class,
                ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class);
        try (var producer = new KafkaProducer<String, String>(props)) {
            producer.send(new ProducerRecord<>(Topics.PENALTY_EVENTS, "dlt-demo", "{ this is not json")).get();
        }

        ConsumerRecord<String, String> record =
                awaitRecord(Topics.PENALTY_EVENTS + Topics.DLT_SUFFIX, "dlt-demo", "");

        assertThat(record.value()).contains("not json");
    }

    @Test
    void overlappingBookingIsRejectedByRealDatabase() {
        book(3L, 48);

        assertThatThrownBy(() -> book(3L, 48)).isInstanceOf(ConflictException.class);
    }

    private Reservation book(Long roomId, int hoursFromNow) {
        Instant start = Instant.now().plus(hoursFromNow, ChronoUnit.HOURS).truncatedTo(ChronoUnit.HOURS);
        return service.create(UUID.randomUUID(), roomId, new TimeRange(start, start.plus(1, ChronoUnit.HOURS)));
    }

    private static String key(Reservation reservation) {
        return String.valueOf(reservation.getId());
    }

    private void awaitStatus(Long id, ReservationStatus expected) {
        long deadline = System.currentTimeMillis() + 20_000;
        while (System.currentTimeMillis() < deadline) {
            ReservationStatus current = repository.findById(id).orElseThrow().getStatus();
            if (current == expected) {
                return;
            }
            sleep(200);
        }
        fail("Reservation " + id + " did not reach " + expected + " within 20 seconds");
    }

    private static ConsumerRecord<String, String> awaitRecord(String topic, String key, String typeSuffix) {
        Map<String, Object> props = Map.of(
                ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, kafka.getBootstrapServers(),
                ConsumerConfig.GROUP_ID_CONFIG, "test-" + UUID.randomUUID(),
                ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest",
                ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class,
                ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);

        try (var consumer = new KafkaConsumer<String, String>(props)) {
            consumer.subscribe(List.of(topic));
            long deadline = System.currentTimeMillis() + 20_000;
            while (System.currentTimeMillis() < deadline) {
                for (ConsumerRecord<String, String> record : consumer.poll(Duration.ofMillis(500))) {
                    if (key.equals(record.key()) && typeOf(record).endsWith(typeSuffix)) {
                        return record;
                    }
                }
            }
        }
        return fail("No " + typeSuffix + " with key " + key + " on " + topic + " within 20 seconds");
    }

    private static String typeOf(ConsumerRecord<String, String> record) {
        var header = record.headers().lastHeader("__TypeId__");
        return header == null ? "" : new String(header.value());
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }
}

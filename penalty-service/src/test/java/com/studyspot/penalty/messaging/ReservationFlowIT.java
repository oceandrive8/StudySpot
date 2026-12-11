package com.studyspot.penalty.messaging;

import static org.assertj.core.api.Assertions.assertThat;

import com.studyspot.common.event.ReservationRequested;
import com.studyspot.common.event.Topics;
import com.studyspot.penalty.support.AbstractKafkaIT;
import java.time.Instant;
import java.util.UUID;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.core.KafkaTemplate;

class ReservationFlowIT extends AbstractKafkaIT {

    // must equal banned.student in V2__seed_demo_data.sql
    private static final UUID BANNED_STUDENT = UUID.fromString("00000000-0000-0000-0000-00000000b4a2");

    @Autowired
    KafkaTemplate<String, Object> template;

    private void sendRequested(long reservationId, UUID userId) {
        Instant start = Instant.now().plusSeconds(3600);
        template.send(Topics.RESERVATION_EVENTS, String.valueOf(reservationId),
                ReservationRequested.of(reservationId, userId, 1L, start, start.plusSeconds(3600)));
    }

    @Test
    void normalStudentGetsPenaltyCheckPassed() {
        sendRequested(2001L, UUID.randomUUID());

        ConsumerRecord<String, String> reply = awaitRecord(Topics.PENALTY_EVENTS, "2001");

        assertThat(typeOf(reply)).endsWith("PenaltyCheckPassed");
    }

    @Test
    void bannedStudentGetsPenaltyCheckFailed() {
        sendRequested(2002L, BANNED_STUDENT);

        ConsumerRecord<String, String> reply = awaitRecord(Topics.PENALTY_EVENTS, "2002");

        assertThat(typeOf(reply)).endsWith("PenaltyCheckFailed");
        assertThat(reply.value()).contains(BANNED_STUDENT.toString()).contains("blocked");
    }
}

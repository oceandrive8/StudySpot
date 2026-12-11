package com.studyspot.penalty.messaging;

import static org.assertj.core.api.Assertions.assertThat;

import com.studyspot.common.event.Topics;
import com.studyspot.penalty.support.AbstractKafkaIT;
import java.util.Map;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.Test;

class DeadLetterIT extends AbstractKafkaIT {

    @Test
    void malformedMessageEndsUpInTheDeadLetterTopic() {
        Map<String, Object> props = Map.of(
                ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, kafka.getBootstrapServers(),
                ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class,
                ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class);

        try (var producer = new KafkaProducer<String, String>(props)) {
            producer.send(new ProducerRecord<>(Topics.RESERVATION_EVENTS, "bad-1", "this is not an event"));
            producer.flush();
        }

        ConsumerRecord<String, String> dead =
                awaitRecord(Topics.RESERVATION_EVENTS + Topics.DLT_SUFFIX, "bad-1");

        assertThat(dead.value()).isEqualTo("this is not an event");
    }
}

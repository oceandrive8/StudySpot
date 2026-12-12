package com.studyspot.reservation.messaging;

import com.studyspot.common.event.Topics;
import java.util.LinkedHashMap;
import java.util.Map;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.serialization.ByteArraySerializer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaOperations;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.ExponentialBackOff;

@Configuration
public class KafkaConfig {

    @Bean
    DefaultErrorHandler kafkaErrorHandler(KafkaTemplate<String, Object> jsonTemplate) {
        var bytesTemplate = new KafkaTemplate<String, Object>(
                jsonTemplate.getProducerFactory().copyWithConfigurationOverride(
                        Map.of(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, ByteArraySerializer.class)));

        Map<Class<?>, KafkaOperations<?, ?>> templates = new LinkedHashMap<>();
        templates.put(byte[].class, bytesTemplate);
        templates.put(Object.class, jsonTemplate);

        var recoverer = new DeadLetterPublishingRecoverer(templates,
                (record, ex) -> new TopicPartition(record.topic() + Topics.DLT_SUFFIX, -1));

        var backOff = new ExponentialBackOff(500L, 2.0);
        backOff.setMaxAttempts(3);
        return new DefaultErrorHandler(recoverer, backOff);
    }

    @Bean
    NewTopic reservationEventsTopic() {
        return TopicBuilder.name(Topics.RESERVATION_EVENTS).partitions(1).replicas(1).build();
    }

    @Bean
    NewTopic penaltyEventsTopic() {
        return TopicBuilder.name(Topics.PENALTY_EVENTS).partitions(1).replicas(1).build();
    }

    @Bean
    NewTopic penaltyEventsDlt() {
        return TopicBuilder.name(Topics.PENALTY_EVENTS + Topics.DLT_SUFFIX).partitions(1).replicas(1).build();
    }
}

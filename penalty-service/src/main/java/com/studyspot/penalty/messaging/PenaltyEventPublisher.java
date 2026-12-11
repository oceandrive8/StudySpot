package com.studyspot.penalty.messaging;

import com.studyspot.common.event.PenaltyCheckFailed;
import com.studyspot.common.event.PenaltyCheckPassed;
import com.studyspot.common.event.Topics;
import java.nio.charset.StandardCharsets;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.slf4j.MDC;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
public class PenaltyEventPublisher {

    static final String CORRELATION_HEADER = "X-Correlation-Id";
    static final String MDC_KEY = "correlationId";

    private final KafkaTemplate<String, Object> template;

    public PenaltyEventPublisher(KafkaTemplate<String, Object> template) {
        this.template = template;
    }

    public void publish(PenaltyCheckPassed event) {
        send(event.reservationId(), event);
    }

    public void publish(PenaltyCheckFailed event) {
        send(event.reservationId(), event);
    }

    private void send(Long reservationId, Object event) {
        var record = new ProducerRecord<String, Object>(
                Topics.PENALTY_EVENTS, String.valueOf(reservationId), event);
        String correlationId = MDC.get(MDC_KEY);
        if (correlationId != null) {
            record.headers().add(CORRELATION_HEADER, correlationId.getBytes(StandardCharsets.UTF_8));
        }
        template.send(record);
    }
}

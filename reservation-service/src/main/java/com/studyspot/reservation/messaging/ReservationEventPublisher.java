package com.studyspot.reservation.messaging;

import com.studyspot.common.event.ReservationCancelled;
import com.studyspot.common.event.ReservationNoShow;
import com.studyspot.common.event.ReservationRequested;
import com.studyspot.common.event.Topics;
import com.studyspot.common.web.Headers;
import java.nio.charset.StandardCharsets;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.slf4j.MDC;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@Component
public class ReservationEventPublisher {

    static final String MDC_KEY = "correlationId";

    private final KafkaTemplate<String, Object> template;

    public ReservationEventPublisher(KafkaTemplate<String, Object> template) {
        this.template = template;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void on(ReservationRequested event) {
        send(event.reservationId(), event);
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void on(ReservationCancelled event) {
        send(event.reservationId(), event);
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void on(ReservationNoShow event) {
        send(event.reservationId(), event);
    }

    private void send(Long reservationId, Object event) {
        var record = new ProducerRecord<String, Object>(
                Topics.RESERVATION_EVENTS, String.valueOf(reservationId), event);
        String correlationId = currentCorrelationId();
        if (correlationId != null) {
            record.headers().add(Headers.CORRELATION_ID, correlationId.getBytes(StandardCharsets.UTF_8));
        }
        template.send(record);
    }

    private static String currentCorrelationId() {
        String fromMdc = MDC.get(MDC_KEY);
        if (fromMdc != null) {
            return fromMdc;
        }
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes) {
            return attributes.getRequest().getHeader(Headers.CORRELATION_ID);
        }
        return null;
    }
}

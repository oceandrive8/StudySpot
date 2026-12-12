package com.studyspot.reservation.messaging;

import com.studyspot.common.event.PenaltyCheckFailed;
import com.studyspot.common.event.PenaltyCheckPassed;
import com.studyspot.common.event.Topics;
import com.studyspot.common.web.Headers;
import com.studyspot.reservation.application.ReservationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.kafka.annotation.KafkaHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

@Component
@KafkaListener(topics = Topics.PENALTY_EVENTS)
public class PenaltyEventListener {

    private static final Logger log = LoggerFactory.getLogger(PenaltyEventListener.class);

    private final ReservationService reservationService;

    public PenaltyEventListener(ReservationService reservationService) {
        this.reservationService = reservationService;
    }

    @KafkaHandler
    void onPassed(PenaltyCheckPassed event,
                  @Header(name = Headers.CORRELATION_ID, required = false) String correlationId) {
        withCorrelation(correlationId, () -> reservationService.handlePenaltyCheckPassed(event.reservationId()));
    }

    @KafkaHandler
    void onFailed(PenaltyCheckFailed event,
                  @Header(name = Headers.CORRELATION_ID, required = false) String correlationId) {
        withCorrelation(correlationId,
                () -> reservationService.handlePenaltyCheckFailed(event.reservationId(), event.reason()));
    }

    @KafkaHandler(isDefault = true)
    void onUnknown(Object payload) {
        log.warn("Ignoring unknown payload type {}", payload.getClass().getName());
    }

    private static void withCorrelation(String correlationId, Runnable action) {
        if (correlationId != null) {
            MDC.put(ReservationEventPublisher.MDC_KEY, correlationId);
        }
        try {
            action.run();
        } finally {
            MDC.remove(ReservationEventPublisher.MDC_KEY);
        }
    }
}

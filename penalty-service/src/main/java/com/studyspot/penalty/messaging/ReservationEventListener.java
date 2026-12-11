package com.studyspot.penalty.messaging;

import com.studyspot.common.event.PenaltyCheckFailed;
import com.studyspot.common.event.PenaltyCheckPassed;
import com.studyspot.common.event.ReservationCancelled;
import com.studyspot.common.event.ReservationNoShow;
import com.studyspot.common.event.ReservationRequested;
import com.studyspot.common.event.Topics;
import com.studyspot.penalty.application.notification.NotificationService;
import com.studyspot.penalty.application.penalty.NoShowService;
import com.studyspot.penalty.application.penalty.PenaltyCheckService;
import com.studyspot.penalty.domain.BookingCheck;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.kafka.annotation.KafkaHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

@Component
@KafkaListener(topics = Topics.RESERVATION_EVENTS)
public class ReservationEventListener {

    private static final Logger log = LoggerFactory.getLogger(ReservationEventListener.class);

    private final PenaltyCheckService checkService;
    private final NoShowService noShowService;
    private final NotificationService notificationService;
    private final PenaltyEventPublisher publisher;

    public ReservationEventListener(PenaltyCheckService checkService,
                                    NoShowService noShowService,
                                    NotificationService notificationService,
                                    PenaltyEventPublisher publisher) {
        this.checkService = checkService;
        this.noShowService = noShowService;
        this.notificationService = notificationService;
        this.publisher = publisher;
    }

    @KafkaHandler
    void onRequested(ReservationRequested event,
                     @Header(name = PenaltyEventPublisher.CORRELATION_HEADER, required = false) String cid) {
        withCorrelation(cid, () -> {
            BookingCheck check = checkService.check(event.userId(), event.reservationId(), event.eventId());
            if (check.allowed()) {
                publisher.publish(PenaltyCheckPassed.of(event.reservationId(), event.userId()));
            } else {
                publisher.publish(PenaltyCheckFailed.of(event.reservationId(), event.userId(), check.reason()));
            }
        });
    }

    @KafkaHandler
    void onNoShow(ReservationNoShow event,
                  @Header(name = PenaltyEventPublisher.CORRELATION_HEADER, required = false) String cid) {
        withCorrelation(cid, () ->
                noShowService.registerNoShow(event.userId(), event.reservationId(), event.eventId()));
    }

    @KafkaHandler
    void onCancelled(ReservationCancelled event,
                     @Header(name = PenaltyEventPublisher.CORRELATION_HEADER, required = false) String cid) {
        withCorrelation(cid, () ->
                notificationService.recordCancelled(event.userId(), event.reservationId(),
                        event.eventId(), event.reason()));
    }

    @KafkaHandler(isDefault = true)
    void onUnknown(Object payload) {
        log.warn("Ignoring unknown payload type {}", payload.getClass().getName());
    }

    private void withCorrelation(String cid, Runnable action) {
        if (cid != null) {
            MDC.put(PenaltyEventPublisher.MDC_KEY, cid);
        }
        try {
            action.run();
        } finally {
            MDC.remove(PenaltyEventPublisher.MDC_KEY);
        }
    }
}

package com.studyspot.penalty.application.penalty;

import com.studyspot.penalty.application.notification.NotificationStore;
import com.studyspot.penalty.application.notification.NotificationTypes;
import com.studyspot.penalty.domain.BookingCheck;
import java.time.Clock;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PenaltyCheckService {

    private final PenaltyAccountStore accounts;
    private final NotificationStore notifications;
    private final Clock clock;

    public PenaltyCheckService(PenaltyAccountStore accounts,
                               NotificationStore notifications,
                               Clock clock) {
        this.accounts = accounts;
        this.notifications = notifications;
        this.clock = clock;
    }

    @Transactional
    public BookingCheck check(UUID userId, Long reservationId, UUID eventId) {
        BookingCheck result = accounts.findByUserId(userId)
                .map(account -> account.checkBooking(clock.instant()))
                .orElseGet(BookingCheck::passed);

        if (result.allowed()) {
            notifications.add(userId, reservationId, eventId,
                    NotificationTypes.RESERVATION_ACCEPTED,
                    "Your reservation request was accepted");
        }
        return result;
    }
}
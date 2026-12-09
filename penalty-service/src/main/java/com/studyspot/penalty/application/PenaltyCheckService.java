package com.studyspot.penalty.application;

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
    public BookingCheck check(UUID userId, UUID reservationId) {
        BookingCheck result = accounts.findByUserId(userId)
                .map(account -> account.checkBooking(clock.instant()))
                .orElseGet(BookingCheck::passed);   // no account = never penalised

        if (result.allowed()) {
            notifications.add(userId, reservationId, "Your reservation request was accepted");
        }

        return result;
    }
}
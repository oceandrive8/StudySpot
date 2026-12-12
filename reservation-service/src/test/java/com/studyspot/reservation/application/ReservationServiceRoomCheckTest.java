package com.studyspot.reservation.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.studyspot.common.error.BusinessRuleException;
import com.studyspot.common.error.NotFoundException;
import com.studyspot.reservation.domain.Reservation;
import com.studyspot.reservation.domain.ReservationStatus;
import com.studyspot.reservation.domain.TimeRange;
import com.studyspot.reservation.persistence.ReservationEntity;
import com.studyspot.reservation.persistence.ReservationPersistenceMapper;
import com.studyspot.reservation.persistence.ReservationRepository;
import com.studyspot.reservation.room.RoomDetails;
import com.studyspot.reservation.room.RoomGateway;
import com.studyspot.reservation.room.RoomServiceUnavailableException;
import java.time.Instant;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.PlatformTransactionManager;

class ReservationServiceRoomCheckTest {

    private static final UUID USER = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final Instant START = Instant.now().plus(1, ChronoUnit.DAYS);
    private static final TimeRange TIME = new TimeRange(START, START.plus(1, ChronoUnit.HOURS));

    private final ReservationRepository repository = mock(ReservationRepository.class);
    private final RoomGateway roomGateway = mock(RoomGateway.class);
    private final ReservationService service =
            new ReservationService(repository, roomGateway, mock(PlatformTransactionManager.class),
                    mock(ApplicationEventPublisher.class));

    @Test
    void roomServiceDownRejectsBookingWithoutTouchingDatabase() {
        when(roomGateway.getRoom(2L)).thenThrow(new RoomServiceUnavailableException(new RuntimeException()));

        assertThatThrownBy(() -> service.create(USER, 2L, TIME)).isInstanceOf(RoomServiceUnavailableException.class);
        verifyNoInteractions(repository);
    }

    @Test
    void unknownRoomRejectsBookingWithoutTouchingDatabase() {
        when(roomGateway.getRoom(99L)).thenThrow(NotFoundException.of("Room", 99L));

        assertThatThrownBy(() -> service.create(USER, 99L, TIME)).isInstanceOf(NotFoundException.class);
        verifyNoInteractions(repository);
    }

    @Test
    void inactiveRoomCannotBeBooked() {
        when(roomGateway.getRoom(8L)).thenReturn(room(8L, 4, false));

        assertThatThrownBy(() -> service.create(USER, 8L, TIME)).isInstanceOf(BusinessRuleException.class);
        verifyNoInteractions(repository);
    }

    @Test
    void activeRoomIsSavedAsPending() {
        when(roomGateway.getRoom(2L)).thenReturn(room(2L, 6, true));
        when(repository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));

        assertThat(service.create(USER, 2L, TIME).getStatus()).isEqualTo(ReservationStatus.PENDING);
    }

    @Test
    void addParticipantChecksRoomCapacity() {
        ReservationEntity entity = ReservationPersistenceMapper.toNewEntity(
                new Reservation(null, USER, 2L, TIME, ReservationStatus.CONFIRMED, null, Instant.now(), List.of()));
        when(repository.findWithParticipantsById(anyLong())).thenReturn(Optional.of(entity));
        when(roomGateway.getRoom(2L)).thenReturn(room(2L, 1, true));

        assertThatThrownBy(() -> service.addParticipant(5L, USER, "Aruzhan"))
                .isInstanceOf(BusinessRuleException.class);
    }

    private static RoomDetails room(Long id, int capacity, boolean active) {
        return new RoomDetails(id, "Room " + id, capacity, active, LocalTime.of(8, 0), LocalTime.of(22, 0));
    }
}

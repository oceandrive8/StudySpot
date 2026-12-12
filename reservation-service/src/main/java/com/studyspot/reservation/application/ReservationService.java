package com.studyspot.reservation.application;

import com.studyspot.common.error.BusinessRuleException;
import com.studyspot.common.error.ConflictException;
import com.studyspot.common.error.NotFoundException;
import com.studyspot.common.event.ReservationCancelled;
import com.studyspot.common.event.ReservationNoShow;
import com.studyspot.common.event.ReservationRequested;
import com.studyspot.reservation.domain.Reservation;
import com.studyspot.reservation.domain.ReservationStatus;
import com.studyspot.reservation.domain.TimeRange;
import com.studyspot.reservation.persistence.ReservationEntity;
import com.studyspot.reservation.persistence.ReservationPersistenceMapper;
import com.studyspot.reservation.persistence.ReservationRepository;
import com.studyspot.reservation.persistence.ReservationSpecifications;
import com.studyspot.reservation.room.RoomDetails;
import com.studyspot.reservation.room.RoomGateway;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class ReservationService {

    private static final Logger log = LoggerFactory.getLogger(ReservationService.class);
    private static final String OVERLAP_MESSAGE = "The room is already booked for an overlapping time";

    private final ReservationRepository repository;
    private final RoomGateway roomGateway;
    private final TransactionTemplate writeTx;
    private final TransactionTemplate readTx;
    private final ApplicationEventPublisher events;

    public ReservationService(ReservationRepository repository, RoomGateway roomGateway,
                              PlatformTransactionManager transactionManager, ApplicationEventPublisher events) {
        this.repository = repository;
        this.roomGateway = roomGateway;
        this.events = events;
        this.writeTx = new TransactionTemplate(transactionManager);
        this.readTx = new TransactionTemplate(transactionManager);
        this.readTx.setReadOnly(true);
    }

    public Reservation create(UUID userId, Long roomId, TimeRange time) {
        RoomDetails room = roomGateway.getRoom(roomId);
        if (!room.active()) {
            throw new BusinessRuleException("Room " + roomId + " is not available for booking");
        }
        return writeTx.execute(status -> save(userId, roomId, time));
    }

    private Reservation save(UUID userId, Long roomId, TimeRange time) {
        Instant now = Instant.now();

        long active = repository.countByUserIdAndStatusIn(userId, ReservationStatus.ACTIVE);
        Reservation.checkActiveLimit(active);

        Reservation reservation = Reservation.create(userId, roomId, time, now);

        if (repository.existsByRoomIdAndStatusInAndStartTimeLessThanAndEndTimeGreaterThan(
                roomId, ReservationStatus.ACTIVE, time.end(), time.start())) {
            throw new ConflictException(OVERLAP_MESSAGE);
        }

        ReservationEntity entity = ReservationPersistenceMapper.toNewEntity(reservation);
        try {
            ReservationEntity saved = repository.saveAndFlush(entity);
            events.publishEvent(ReservationRequested.of(
                    saved.getId(), userId, roomId, time.start(), time.end()));
            return ReservationPersistenceMapper.toDomain(saved);
        } catch (DataIntegrityViolationException ex) {
            throw new ConflictException(OVERLAP_MESSAGE);
        }
    }

    @Transactional(readOnly = true)
    public Reservation get(Long id, UUID userId, boolean privileged) {
        return ReservationPersistenceMapper.toDomain(loadVisible(id, userId, privileged));
    }

    @Transactional(readOnly = true)
    public List<Reservation> listMine(UUID userId) {
        return repository.findByUserIdOrderByStartTimeDesc(userId).stream()
                .map(ReservationPersistenceMapper::toDomain)
                .toList();
    }

    @Transactional(readOnly = true)
    public Page<Reservation> search(ReservationSearchCriteria criteria, Pageable pageable) {
        return repository.findAll(ReservationSpecifications.matching(criteria), pageable)
                .map(ReservationPersistenceMapper::toDomain);
    }

    @Transactional
    public Reservation cancel(Long id, UUID userId, boolean privileged, String reason) {
        ReservationEntity entity = loadVisible(id, userId, privileged);
        Reservation reservation = ReservationPersistenceMapper.toDomain(entity);
        reservation.cancel(reason);
        ReservationPersistenceMapper.copyToEntity(reservation, entity);
        events.publishEvent(ReservationCancelled.of(entity.getId(), entity.getUserId(), reason));
        return ReservationPersistenceMapper.toDomain(entity);
    }

    @Transactional
    public Reservation markNoShow(Long id) {
        ReservationEntity entity = repository.findWithParticipantsById(id)
                .orElseThrow(() -> NotFoundException.of("Reservation", id));
        Reservation reservation = ReservationPersistenceMapper.toDomain(entity);
        reservation.markNoShow(Instant.now());
        ReservationPersistenceMapper.copyToEntity(reservation, entity);
        events.publishEvent(ReservationNoShow.of(entity.getId(), entity.getUserId()));
        return ReservationPersistenceMapper.toDomain(entity);
    }

    public Reservation addParticipant(Long id, UUID userId, String name) {
        Long roomId = readTx.execute(status -> loadVisible(id, userId, false).getRoomId());
        RoomDetails room = roomGateway.getRoom(roomId);
        return writeTx.execute(status -> {
            ReservationEntity entity = loadVisible(id, userId, false);
            Reservation reservation = ReservationPersistenceMapper.toDomain(entity);
            reservation.addParticipant(name, room.capacity());
            ReservationPersistenceMapper.copyToEntity(reservation, entity);
            return ReservationPersistenceMapper.toDomain(entity);
        });
    }

    @Transactional
    public void handlePenaltyCheckPassed(Long reservationId) {
        ReservationEntity entity = repository.findWithParticipantsById(reservationId)
                .orElseThrow(() -> NotFoundException.of("Reservation", reservationId));
        if (entity.getStatus() != ReservationStatus.PENDING) {
            log.info("Ignoring PenaltyCheckPassed for reservation {} in status {}", reservationId, entity.getStatus());
            return;
        }
        Reservation reservation = ReservationPersistenceMapper.toDomain(entity);
        reservation.confirm();
        ReservationPersistenceMapper.copyToEntity(reservation, entity);
    }

    @Transactional
    public void handlePenaltyCheckFailed(Long reservationId, String reason) {
        ReservationEntity entity = repository.findWithParticipantsById(reservationId)
                .orElseThrow(() -> NotFoundException.of("Reservation", reservationId));
        if (entity.getStatus() != ReservationStatus.PENDING) {
            log.info("Ignoring PenaltyCheckFailed for reservation {} in status {}", reservationId, entity.getStatus());
            return;
        }
        Reservation reservation = ReservationPersistenceMapper.toDomain(entity);
        reservation.cancel(reason);
        ReservationPersistenceMapper.copyToEntity(reservation, entity);
        events.publishEvent(ReservationCancelled.of(entity.getId(), entity.getUserId(), reason));
    }

    private ReservationEntity loadVisible(Long id, UUID userId, boolean privileged) {
        ReservationEntity entity = repository.findWithParticipantsById(id)
                .orElseThrow(() -> NotFoundException.of("Reservation", id));
        if (!privileged && !entity.getUserId().equals(userId)) {
            throw new AccessDeniedException("Reservation " + id + " belongs to another user");
        }
        return entity;
    }
}

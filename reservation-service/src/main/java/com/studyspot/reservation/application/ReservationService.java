
package com.studyspot.reservation.application;

import com.studyspot.common.error.BusinessRuleException;
import com.studyspot.common.error.ConflictException;
import com.studyspot.common.event.ReservationCancelled;
import com.studyspot.common.event.ReservationRequested;
import com.studyspot.common.event.Topics;
import com.studyspot.reservation.domain.Reservation;
import com.studyspot.reservation.domain.ReservationStatus;
import com.studyspot.reservation.domain.TimeRange;
import com.studyspot.reservation.persistence.entity.ReservationEntity;
import com.studyspot.reservation.persistence.repository.ReservationRepository;
import com.studyspot.reservation.web.dto.CreateReservationRequest;
import com.studyspot.reservation.web.dto.ReservationResponse;
import com.studyspot.reservation.web.dto.RoomResponse;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.data.domain.PageRequest;

@Service
public class ReservationService {

    private final ReservationRepository repository;

    private final KafkaTemplate<String, Object> kafkaTemplate;

    private final RestClient roomClient;

    private final ZoneId bookingZone;

    public ReservationService(
            ReservationRepository repository,
            KafkaTemplate<String, Object> kafkaTemplate,
            RestClient.Builder roomClientBuilder,
            @Value("${studyspot.room-service-url}") String roomServiceUrl,
            @Value("${studyspot.booking-zone:Asia/Almaty}") String bookingZone
    ) {
        this.repository = repository;
        this.kafkaTemplate = kafkaTemplate;
        this.roomClient = roomClientBuilder
                .baseUrl(roomServiceUrl)
                .build();
        this.bookingZone = ZoneId.of(bookingZone);
    }

    @Transactional
    public ReservationResponse create(
            CreateReservationRequest request,
            Jwt jwt
    ) {
        UUID userId = getUserId(jwt);

        TimeRange time = new TimeRange(
                request.startTime(),
                request.endTime()
        );

        RoomResponse room = getRoom(request.roomId(), jwt);

        validateRoom(room, time, request.participants());

        long activeCount = repository.countByUserIdAndStatusIn(
                userId,
                ReservationStatus.ACTIVE
        );

        Reservation.checkActiveLimit(activeCount);

        List<ReservationEntity> overlapping =
                repository.findByRoomIdAndStartTimeLessThanAndEndTimeGreaterThanAndStatusIn(
                        request.roomId(),
                        time.end(),
                        time.start(),
                        ReservationStatus.ACTIVE
                );

        if (!overlapping.isEmpty()) {
            throw new ConflictException(
                    "This room is already reserved during that time"
            );
        }

        Reservation reservation = Reservation.create(
                userId,
                request.roomId(),
                time,
                Instant.now()
        );

        if (request.participants() != null) {
            request.participants().forEach(reservation::addParticipant);
        }

        ReservationEntity saved = repository.save(
                ReservationEntity.fromDomain(reservation)
        );

        ReservationRequested event = ReservationRequested.of(
                saved.getId(),
                userId,
                saved.getRoomId(),
                saved.getStartTime(),
                saved.getEndTime()
        );

        kafkaTemplate.send(
                Topics.RESERVATION_EVENTS,
                String.valueOf(saved.getId()),
                event
        );

        return ReservationResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public List<ReservationResponse> findMine(Jwt jwt) {
        UUID userId = getUserId(jwt);

        return repository.findByUserId(userId)
                .stream()
                .map(ReservationResponse::from)
                .toList();
    }
    @Transactional(readOnly = true)
    public List<ReservationResponse> findAll(int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid pagination parameters"
            );
        }

        return repository.findAll(PageRequest.of(page, size))
                .stream()
                .map(ReservationResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public ReservationResponse findMineById(
            Long id,
            Jwt jwt
    ) {
        UUID userId = getUserId(jwt);

        ReservationEntity entity = getReservation(id);

        checkOwnership(entity, userId);

        return ReservationResponse.from(entity);
    }

    @Transactional
    public void cancel(
            Long id,
            String reason,
            Jwt jwt
    ) {
        UUID userId = getUserId(jwt);

        ReservationEntity entity = getReservation(id);

        checkOwnership(entity, userId);

        Reservation reservation = entity.toDomain();

        reservation.cancel(reason);

        entity.updateFromDomain(reservation);

        ReservationCancelled event = ReservationCancelled.of(
                id,
                userId,
                reason
        );

        kafkaTemplate.send(
                Topics.RESERVATION_EVENTS,
                String.valueOf(id),
                event
        );
    }

    private void validateRoom(
            RoomResponse room,
            TimeRange time,
            List<String> participants
    ) {
        if (!room.active()) {
            throw new BusinessRuleException(
                    "This room is not active"
            );
        }

        int peopleCount = 1;

        if (participants != null) {
            peopleCount += participants.size();
        }

        if (peopleCount > room.capacity()) {
            throw new BusinessRuleException(
                    "The number of participants exceeds room capacity"
            );
        }

        var start = time.start().atZone(bookingZone);
        var end = time.end().atZone(bookingZone);

        if (!start.toLocalDate().equals(end.toLocalDate())) {
            throw new BusinessRuleException(
                    "Reservations cannot cross midnight"
            );
        }

        if (start.toLocalTime().isBefore(room.openFrom())
                || end.toLocalTime().isAfter(room.openTo())) {
            throw new BusinessRuleException(
                    "Reservation is outside room opening hours"
            );
        }
    }

    private RoomResponse getRoom(
            Long roomId,
            Jwt jwt
    ) {
        try {
            RoomResponse room = roomClient.get()
                    .uri("/api/v1/rooms/{id}", roomId)
                    .header(
                            HttpHeaders.AUTHORIZATION,
                            "Bearer " + jwt.getTokenValue()
                    )
                    .retrieve()
                    .body(RoomResponse.class);

            if (room == null) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "Room service returned an empty response"
                );
            }

            return room;

        } catch (RestClientResponseException exception) {

            if (exception.getStatusCode().value() == 404) {
                throw new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Room was not found"
                );
            }

            if (exception.getStatusCode().value() == 401
                    || exception.getStatusCode().value() == 403) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "Room service rejected the authentication token"
                );
            }

            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Could not validate room availability"
            );

        } catch (RestClientException exception) {

            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Room service is unavailable"
            );
        }
    }

    private ReservationEntity getReservation(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Reservation was not found"
                ));
    }

    private void checkOwnership(
            ReservationEntity entity,
            UUID userId
    ) {
        if (!entity.getUserId().equals(userId)) {
            throw new AccessDeniedException(
                    "You cannot access this reservation"
            );
        }
    }

    private UUID getUserId(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}

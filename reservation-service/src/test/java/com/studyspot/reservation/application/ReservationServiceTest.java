
package com.studyspot.reservation.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.studyspot.common.error.BusinessRuleException;
import com.studyspot.common.error.ConflictException;
import com.studyspot.common.event.ReservationRequested;
import com.studyspot.common.event.Topics;
import com.studyspot.reservation.domain.ReservationStatus;
import com.studyspot.reservation.persistence.entity.ReservationEntity;
import com.studyspot.reservation.persistence.repository.ReservationRepository;
import com.studyspot.reservation.web.dto.CreateReservationRequest;
import com.studyspot.reservation.web.dto.ReservationResponse;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

@ExtendWith(MockitoExtension.class)
class ReservationServiceTest {

    private static final UUID USER_ID =
            UUID.fromString("00000000-0000-0000-0000-000000000001");

    private static final Instant START =
            LocalDate.now()
                    .plusDays(3)
                    .atTime(10, 0)
                    .toInstant(ZoneOffset.UTC);

    private static final Instant END = START.plusSeconds(3600);

    @Mock
    private ReservationRepository repository;

    @Mock
    private KafkaTemplate<String, Object> kafkaTemplate;

    private ReservationService reservationService;

    private MockRestServiceServer roomServer;

    private Jwt jwt;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();

        roomServer = MockRestServiceServer.bindTo(builder).build();

        reservationService = new ReservationService(
                repository,
                kafkaTemplate,
                builder,
                "http://room-service",
                "Asia/Almaty"
        );

        jwt = Jwt.withTokenValue("test-token")
                .header("alg", "HS256")
                .subject(USER_ID.toString())
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(3600))
                .build();
    }

    @Test
    void createReservationSavesPendingReservationAndPublishesEvent() {
        mockActiveRoom(5);

        when(repository.countByUserIdAndStatusIn(
                USER_ID,
                ReservationStatus.ACTIVE
        )).thenReturn(0L);

        when(repository.findByRoomIdAndStartTimeLessThanAndEndTimeGreaterThanAndStatusIn(
                eq(1L),
                eq(END),
                eq(START),
                eq(ReservationStatus.ACTIVE)
        )).thenReturn(List.of());

        when(repository.save(any(ReservationEntity.class)))
                .thenAnswer(invocation -> {
                    ReservationEntity entity = invocation.getArgument(0);
                    ReflectionTestUtils.setField(entity, "id", 42L);
                    return entity;
                });

        CreateReservationRequest request = new CreateReservationRequest(
                1L,
                START,
                END,
                List.of("Alex", "Sarah")
        );

        ReservationResponse response =
                reservationService.create(request, jwt);

        roomServer.verify();

        assertThat(response.id()).isEqualTo(42L);
        assertThat(response.userId()).isEqualTo(USER_ID);
        assertThat(response.roomId()).isEqualTo(1L);
        assertThat(response.status()).isEqualTo("PENDING");
        assertThat(response.participants())
                .containsExactly("Alex", "Sarah");

        verify(repository).save(any(ReservationEntity.class));

        verify(kafkaTemplate).send(
                eq(Topics.RESERVATION_EVENTS),
                eq("42"),
                any(ReservationRequested.class)
        );
    }

    @Test
    void inactiveRoomCannotBeReserved() {
        mockRoom("""
                {
                  "id": 1,
                  "name": "Study Room",
                  "floor": 1,
                  "capacity": 5,
                  "active": false,
                  "openFrom": "00:00:00",
                  "openTo": "23:59:00",
                  "equipment": []
                }
                """);

        CreateReservationRequest request = validRequest();

        assertThatThrownBy(() ->
                reservationService.create(request, jwt)
        ).isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("not active");

        verify(repository, never()).save(any());
        verify(kafkaTemplate, never()).send(
                eq(Topics.RESERVATION_EVENTS),
                eq("1"),
                any(Object.class)
        );
    }

    @Test
    void reservationCannotExceedRoomCapacity() {
        mockActiveRoom(2);

        CreateReservationRequest request = new CreateReservationRequest(
                1L,
                START,
                END,
                List.of("Alex", "Sarah")
        );

        assertThatThrownBy(() ->
                reservationService.create(request, jwt)
        ).isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("capacity");

        verify(repository, never()).save(any());
    }

    @Test
    void userCannotExceedThreeActiveReservations() {
        mockActiveRoom(5);

        when(repository.countByUserIdAndStatusIn(
                USER_ID,
                ReservationStatus.ACTIVE
        )).thenReturn(3L);

        assertThatThrownBy(() ->
                reservationService.create(validRequest(), jwt)
        ).isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("active reservations");

        verify(repository, never()).save(any());
    }

    @Test
    void roomCannotBeReservedTwiceForOverlappingTime() {
        mockActiveRoom(5);

        when(repository.countByUserIdAndStatusIn(
                USER_ID,
                ReservationStatus.ACTIVE
        )).thenReturn(0L);

        ReservationEntity existingReservation =
                org.mockito.Mockito.mock(ReservationEntity.class);

        when(repository.findByRoomIdAndStartTimeLessThanAndEndTimeGreaterThanAndStatusIn(
                eq(1L),
                eq(END),
                eq(START),
                eq(ReservationStatus.ACTIVE)
        )).thenReturn(List.of(existingReservation));

        assertThatThrownBy(() ->
                reservationService.create(validRequest(), jwt)
        ).isInstanceOf(ConflictException.class)
                .hasMessageContaining("already reserved");

        verify(repository, never()).save(any());
    }

    private CreateReservationRequest validRequest() {
        return new CreateReservationRequest(
                1L,
                START,
                END,
                List.of("Alex")
        );
    }

    private void mockActiveRoom(int capacity) {
        mockRoom("""
                {
                  "id": 1,
                  "name": "Study Room",
                  "floor": 1,
                  "capacity": %d,
                  "active": true,
                  "openFrom": "00:00:00",
                  "openTo": "23:59:00",
                  "equipment": []
                }
                """.formatted(capacity));
    }

    private void mockRoom(String responseBody) {
        roomServer.expect(requestTo(
                        "http://room-service/api/v1/rooms/1"
                ))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header(
                        "Authorization",
                        "Bearer test-token"
                ))
                .andRespond(withSuccess(
                        responseBody,
                        MediaType.APPLICATION_JSON
                ));
    }
}

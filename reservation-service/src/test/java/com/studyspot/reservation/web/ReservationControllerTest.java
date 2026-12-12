package com.studyspot.reservation.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.studyspot.common.error.GlobalExceptionHandler;
import com.studyspot.reservation.application.ReservationService;
import com.studyspot.reservation.config.SecurityConfig;
import com.studyspot.reservation.domain.Reservation;
import com.studyspot.reservation.domain.ReservationStatus;
import com.studyspot.reservation.domain.TimeRange;
import com.studyspot.reservation.room.RoomServiceUnavailableException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = ReservationController.class,
        properties = "studyspot.jwt.secret=test-secret-test-secret-test-secret-123")
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
class ReservationControllerTest {

    private static final UUID USER = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final Instant START = Instant.now().plus(1, ChronoUnit.HOURS);
    private static final Instant END = START.plus(1, ChronoUnit.HOURS);

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ReservationService reservationService;

    private static JwtRequestPostProcessor as(String role) {
        return jwt().jwt(j -> j.subject(USER.toString()))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    private Reservation sample(Long id, ReservationStatus status) {
        return new Reservation(id, USER, 2L, new TimeRange(START, END),
                status, null, Instant.now(), List.of());
    }

    @Test
    void createReturns201WithLocationAndBody() throws Exception {
        when(reservationService.create(eq(USER), eq(2L), any(TimeRange.class)))
                .thenReturn(sample(5L, ReservationStatus.PENDING));

        mockMvc.perform(post("/api/v1/reservations")
                        .with(jwt().jwt(j -> j.subject(USER.toString())))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"roomId":2,"startTime":"%s","endTime":"%s"}
                                """.formatted(START, END)))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/v1/reservations/5"))
                .andExpect(jsonPath("$.id").value(5))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.roomId").value(2));
    }

    @Test
    void listMineReturnsOwnReservations() throws Exception {
        when(reservationService.listMine(eq(USER)))
                .thenReturn(List.of(sample(5L, ReservationStatus.PENDING)));

        mockMvc.perform(get("/api/v1/reservations/my")
                        .with(jwt().jwt(j -> j.subject(USER.toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(5));
    }

    @Test
    void getReturnsReservation() throws Exception {
        when(reservationService.get(eq(5L), eq(USER), eq(false)))
                .thenReturn(sample(5L, ReservationStatus.CONFIRMED));

        mockMvc.perform(get("/api/v1/reservations/5")
                        .with(jwt().jwt(j -> j.subject(USER.toString()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(5))
                .andExpect(jsonPath("$.status").value("CONFIRMED"));
    }

    @Test
    void cancelReturnsCancelledStatus() throws Exception {
        when(reservationService.cancel(eq(5L), eq(USER), eq(false), any()))
                .thenReturn(sample(5L, ReservationStatus.CANCELLED));

        mockMvc.perform(post("/api/v1/reservations/5/cancel")
                        .with(jwt().jwt(j -> j.subject(USER.toString())))
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
    }

    @Test
    void createReturns503WhenRoomServiceIsUnavailable() throws Exception {
        when(reservationService.create(eq(USER), eq(2L), any(TimeRange.class)))
                .thenThrow(new RoomServiceUnavailableException(new RuntimeException("Connection refused")));

        mockMvc.perform(post("/api/v1/reservations")
                        .with(jwt().jwt(j -> j.subject(USER.toString())))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"roomId":2,"startTime":"%s","endTime":"%s"}
                                """.formatted(START, END)))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value(503))
                .andExpect(jsonPath("$.detail").value("Room service unavailable, try again later"));
    }

    // 401: no token

    @Test
    void createWithoutTokenIs401() throws Exception {
        mockMvc.perform(post("/api/v1/reservations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"roomId":2,"startTime":"%s","endTime":"%s"}
                                """.formatted(START, END)))
                .andExpect(status().isUnauthorized());
        verify(reservationService, never()).create(any(), anyLong(), any());
    }

    @Test
    void listMineWithoutTokenIs401() throws Exception {
        mockMvc.perform(get("/api/v1/reservations/my")).andExpect(status().isUnauthorized());
    }

    @Test
    void getWithoutTokenIs401() throws Exception {
        mockMvc.perform(get("/api/v1/reservations/5")).andExpect(status().isUnauthorized());
    }

    @Test
    void cancelWithoutTokenIs401() throws Exception {
        mockMvc.perform(post("/api/v1/reservations/5/cancel")).andExpect(status().isUnauthorized());
        verify(reservationService, never()).cancel(anyLong(), any(), anyBoolean(), any());
    }

    @Test
    void searchWithoutTokenIs401() throws Exception {
        mockMvc.perform(get("/api/v1/reservations")).andExpect(status().isUnauthorized());
    }

    @Test
    void noShowWithoutTokenIs401() throws Exception {
        mockMvc.perform(patch("/api/v1/reservations/5/no-show")).andExpect(status().isUnauthorized());
        verify(reservationService, never()).markNoShow(anyLong());
    }

    // 403: wrong role

    @Test
    void studentCannotSearchAllReservations() throws Exception {
        mockMvc.perform(get("/api/v1/reservations").with(as("STUDENT")))
                .andExpect(status().isForbidden());
        verify(reservationService, never()).search(any(), any());
    }

    @Test
    void studentCannotMarkNoShow() throws Exception {
        mockMvc.perform(patch("/api/v1/reservations/5/no-show").with(as("STUDENT")))
                .andExpect(status().isForbidden());
        verify(reservationService, never()).markNoShow(anyLong());
    }

    // privileged roles pass

    @Test
    void librarianCanSearchAllReservations() throws Exception {
        when(reservationService.search(any(), any()))
                .thenReturn(new PageImpl<>(List.of(sample(5L, ReservationStatus.CONFIRMED))));

        mockMvc.perform(get("/api/v1/reservations").with(as("LIBRARIAN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(5));
    }

    @Test
    void adminCanMarkNoShow() throws Exception {
        when(reservationService.markNoShow(5L)).thenReturn(sample(5L, ReservationStatus.NO_SHOW));

        mockMvc.perform(patch("/api/v1/reservations/5/no-show").with(as("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("NO_SHOW"));
    }
}

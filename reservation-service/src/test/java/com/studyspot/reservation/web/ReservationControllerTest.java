package com.studyspot.reservation.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.studyspot.reservation.application.ReservationService;
import com.studyspot.reservation.domain.Reservation;
import com.studyspot.reservation.domain.ReservationStatus;
import com.studyspot.reservation.domain.TimeRange;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(ReservationController.class)
class ReservationControllerTest {

    private static final UUID USER = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final Instant START = Instant.now().plus(1, ChronoUnit.HOURS);
    private static final Instant END = START.plus(1, ChronoUnit.HOURS);

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ReservationService reservationService;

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
                                {"roomId":2,"start":"%s","end":"%s"}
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
}

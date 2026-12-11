package com.studyspot.room.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.studyspot.common.error.GlobalExceptionHandler;
import com.studyspot.common.error.NotFoundException;
import com.studyspot.room.application.RoomService;
import com.studyspot.room.config.SecurityConfig;
import com.studyspot.room.domain.Equipment;
import com.studyspot.room.domain.EquipmentType;
import com.studyspot.room.domain.OpeningHours;
import com.studyspot.room.domain.Room;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = {RoomController.class, EquipmentController.class},
        properties = "studyspot.jwt.secret=test-secret-test-secret-test-secret-123")
@Import({SecurityConfig.class, GlobalExceptionHandler.class})
class RoomControllerTest {

    private static final String VALID_ROOM = """
            {"name":"Room X","floor":1,"capacity":4,"openFrom":"08:00","openTo":"20:00",
             "equipment":[{"type":"PROJECTOR","quantity":1}]}
            """;

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private RoomService roomService;

    private static JwtRequestPostProcessor as(String role) {
        return jwt().authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    private static Room sampleRoom() {
        return Room.restore(1L, "Room X", 1, 4, true,
                new OpeningHours(LocalTime.of(8, 0), LocalTime.of(20, 0)),
                List.of(new Equipment(7L, EquipmentType.PROJECTOR, 1)));
    }

    // ---------- 401: no token ----------

    @Test
    void getWithoutTokenIs401() throws Exception {
        mvc.perform(get("/api/v1/rooms/1")).andExpect(status().isUnauthorized());
    }

    @Test
    void searchWithoutTokenIs401() throws Exception {
        mvc.perform(get("/api/v1/rooms")).andExpect(status().isUnauthorized());
    }

    // ---------- 403: wrong role ----------

    @Test
    void studentCannotCreateRoom() throws Exception {
        mvc.perform(post("/api/v1/rooms").with(as("STUDENT"))
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_ROOM))
                .andExpect(status().isForbidden());
        verify(roomService, never()).create(any(), anyList());
    }

    @Test
    void studentCannotDeactivateRoom() throws Exception {
        mvc.perform(patch("/api/v1/rooms/1/active").with(as("STUDENT"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"active\":false}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void studentCannotRemoveEquipment() throws Exception {
        mvc.perform(delete("/api/v1/rooms/1/equipment/7").with(as("STUDENT")))
                .andExpect(status().isForbidden());
        verify(roomService, never()).removeEquipment(anyLong(), anyLong());
    }

    // ---------- happy paths ----------

    @Test
    void studentCanReadRoom() throws Exception {
        when(roomService.get(1L)).thenReturn(sampleRoom());

        mvc.perform(get("/api/v1/rooms/1").with(as("STUDENT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.active").value(true))
                .andExpect(jsonPath("$.capacity").value(4))
                .andExpect(jsonPath("$.equipment[0].type").value("PROJECTOR"));
    }

    @Test
    void librarianCreatesRoom() throws Exception {
        when(roomService.create(any(), anyList())).thenReturn(sampleRoom());

        mvc.perform(post("/api/v1/rooms").with(as("LIBRARIAN"))
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_ROOM))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/v1/rooms/1"))
                .andExpect(jsonPath("$.name").value("Room X"));
    }

    @Test
    void adminAddsEquipment() throws Exception {
        when(roomService.addEquipment(eq(1L), any())).thenReturn(new Equipment(9L, EquipmentType.MONITOR, 2));

        mvc.perform(post("/api/v1/rooms/1/equipment").with(as("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"type\":\"MONITOR\",\"quantity\":2}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/v1/rooms/1/equipment/9"));
    }

    // ---------- error format (ProblemDetail) ----------

    @Test
    void invalidBodyIs400ProblemDetailWithFieldErrors() throws Exception {
        String invalid = """
                {"name":"","floor":1,"capacity":0,"openFrom":"08:00","openTo":"20:00"}
                """;
        mvc.perform(post("/api/v1/rooms").with(as("LIBRARIAN"))
                        .contentType(MediaType.APPLICATION_JSON).content(invalid))
                .andExpect(status().isBadRequest())
                .andExpect(header().string("Content-Type", MediaType.APPLICATION_PROBLEM_JSON_VALUE))
                .andExpect(jsonPath("$.errors.name").exists())
                .andExpect(jsonPath("$.errors.capacity").exists());
    }

    @Test
    void unknownRoomIs404ProblemDetail() throws Exception {
        when(roomService.get(42L)).thenThrow(NotFoundException.of("Room", 42L));

        mvc.perform(get("/api/v1/rooms/42").with(as("STUDENT")).header("X-Correlation-Id", "test-corr-123"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.detail").value("Room with id 42 not found"))
                .andExpect(jsonPath("$.correlationId").value("test-corr-123"));
    }
}

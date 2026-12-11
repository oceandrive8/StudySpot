package com.studyspot.room.integration;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Full stack against a real PostgreSQL in Docker: Flyway migrations + seed, JPA, search.
 * Skipped automatically when Docker is not running.
 */
@SpringBootTest(properties = "studyspot.jwt.secret=test-secret-test-secret-test-secret-123")
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class RoomIntegrationIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

    @Autowired
    private MockMvc mvc;

    @Test
    void seedDataIsLoaded() throws Exception {
        mvc.perform(get("/api/v1/rooms").param("floor", "1")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_STUDENT"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3));
    }

    @Test
    void createRoomThenFindItByEquipment() throws Exception {
        String body = """
                {"name":"IT Test Room","floor":4,"capacity":5,"openFrom":"09:00","openTo":"18:00",
                 "equipment":[{"type":"PROJECTOR","quantity":1},{"type":"WHITEBOARD","quantity":1}]}
                """;
        mvc.perform(post("/api/v1/rooms")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_LIBRARIAN")))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.equipment.length()").value(2));

        mvc.perform(get("/api/v1/rooms")
                        .param("floor", "4").param("equipmentType", "PROJECTOR")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_STUDENT"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].name").value("IT Test Room"))
                .andExpect(jsonPath("$.content[0].equipment.length()").value(2));
    }

    @Test
    void duplicateNameIs409() throws Exception {
        String body = """
                {"name":"room 1.01 quiet","floor":1,"capacity":2,"openFrom":"08:00","openTo":"20:00"}
                """;
        mvc.perform(post("/api/v1/rooms")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict());
    }

    @Test
    void inactiveSeedRoomIsExposedAsInactive() throws Exception {
        mvc.perform(get("/api/v1/rooms/8").with(jwt().authorities(new SimpleGrantedAuthority("ROLE_STUDENT"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));
    }
}

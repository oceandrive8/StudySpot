package com.studyspot.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

/** The gateway starts with the route config even when no service is running. */
@SpringBootTest(properties = {
        "studyspot.jwt.secret=gateway-test-secret-0123456789-abcdefg",
        "studyspot.cors.allowed-origin=http://localhost:3000"
})
class GatewayApplicationTest {

    @Test
    void contextLoads() {
    }
}

package com.studyspot.reservation.room;

import com.studyspot.common.web.Headers;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.HttpExchange;

@HttpExchange("/api/v1/rooms")
public interface RoomClient {

    @GetExchange("/{id}")
    RoomDetails getRoom(
            @PathVariable Long id,
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestHeader(name = Headers.CORRELATION_ID, required = false) String correlationId);
}

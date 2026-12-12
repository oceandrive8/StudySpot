package com.studyspot.reservation.room;

import com.studyspot.common.error.ApiException;
import org.springframework.http.HttpStatus;

public class RoomServiceUnavailableException extends ApiException {

    public RoomServiceUnavailableException(Throwable cause) {
        super(HttpStatus.SERVICE_UNAVAILABLE, "Service unavailable", "Room service unavailable, try again later");
        initCause(cause);
    }
}

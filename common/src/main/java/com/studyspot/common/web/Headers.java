package com.studyspot.common.web;

/** HTTP header names shared by the gateway and all services. */
public final class Headers {

    /** Set by the gateway on every request and echoed in every response. */
    public static final String CORRELATION_ID = "X-Correlation-Id";

    private Headers() {
    }
}

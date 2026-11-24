package com.syspyme.common;

import java.util.Map;

import org.springframework.http.HttpStatus;

public class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final Object body;

    public ApiException(HttpStatus status, String message) {
        super(message);
        this.status = status;
        this.body = Map.of("error", message);
    }

    public ApiException(HttpStatus status, Object body) {
        super(String.valueOf(body));
        this.status = status;
        this.body = body;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public Object getBody() {
        return body;
    }
}

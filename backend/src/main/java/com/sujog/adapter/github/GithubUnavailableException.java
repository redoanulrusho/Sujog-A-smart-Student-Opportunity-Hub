package com.sujog.adapter.github;

import org.springframework.http.HttpStatus;

public class GithubUnavailableException extends RuntimeException {

    private final HttpStatus status;

    public GithubUnavailableException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus status() {
        return status;
    }
}

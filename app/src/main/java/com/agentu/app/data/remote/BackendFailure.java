package com.agentu.app.data.remote;

public final class BackendFailure extends RuntimeException {
    private final int status;

    BackendFailure(String message, int status) {
        super(message);
        this.status = status;
    }

    public int httpStatus() {
        return status;
    }

    public boolean requiresSignIn() {
        return status == 401;
    }
}

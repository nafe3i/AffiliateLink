package com.affiliatelink.common.exception.profil;

public class PasswordRequiredException extends RuntimeException {
    private String message;

    public PasswordRequiredException(String message) {
        this.message = message;
    }
}

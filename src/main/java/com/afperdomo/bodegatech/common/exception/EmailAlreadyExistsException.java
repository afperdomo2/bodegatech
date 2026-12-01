package com.afperdomo.bodegatech.common.exception;

public class EmailAlreadyExistsException extends BusinessException {

    private final String email;

    public EmailAlreadyExistsException(String email) {
        super("EMAIL_ALREADY_EXISTS", "Ya existe una cuenta con el email '" + email + "'");
        this.email = email;
    }

    public String getEmail() {
        return email;
    }
}

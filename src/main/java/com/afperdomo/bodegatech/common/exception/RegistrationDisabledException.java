package com.afperdomo.bodegatech.common.exception;

public class RegistrationDisabledException extends BusinessException {

    public RegistrationDisabledException() {
        super("REGISTRATION_DISABLED", "El registro de nuevas cuentas está deshabilitado");
    }
}

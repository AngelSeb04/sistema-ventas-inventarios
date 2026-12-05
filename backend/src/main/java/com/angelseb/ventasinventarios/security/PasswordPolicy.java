package com.angelseb.ventasinventarios.security;

import com.angelseb.ventasinventarios.common.error.ApiException;
import org.springframework.http.HttpStatus;

import java.nio.charset.StandardCharsets;

public final class PasswordPolicy {

    private PasswordPolicy() {
    }

    static boolean fitsBcrypt(String password) {
        return password.getBytes(StandardCharsets.UTF_8).length <= 72;
    }

    public static void validate(String password) {
        if (password.isBlank() || password.codePointCount(0, password.length()) < 12 || !fitsBcrypt(password)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_PASSWORD",
                    "La contraseña requiere al menos 12 caracteres y un máximo de 72 bytes UTF-8.");
        }
    }
}

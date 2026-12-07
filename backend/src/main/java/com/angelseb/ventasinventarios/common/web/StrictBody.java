package com.angelseb.ventasinventarios.common.web;

import com.fasterxml.jackson.annotation.JsonAnySetter;

public interface StrictBody {
    @JsonAnySetter
    default void rejectUnknownField(String name, Object value) {
        throw new IllegalArgumentException("El cuerpo contiene un campo no permitido.");
    }
}

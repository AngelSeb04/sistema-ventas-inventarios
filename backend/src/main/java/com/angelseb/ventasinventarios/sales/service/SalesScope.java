package com.angelseb.ventasinventarios.sales.service;

import com.angelseb.ventasinventarios.security.AuthenticatedUser;
import com.angelseb.ventasinventarios.users.entity.UserRole;

public final class SalesScope {

    private SalesScope() {
    }

    public static Long sellerId(AuthenticatedUser actor) {
        return actor.role() == UserRole.ADMIN ? null : actor.id();
    }
}

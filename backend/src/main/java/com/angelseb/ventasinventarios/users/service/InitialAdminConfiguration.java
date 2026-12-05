package com.angelseb.ventasinventarios.users.service;

import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "app.bootstrap-admin.enabled", havingValue = "true")
class InitialAdminConfiguration {

    @Bean
    ApplicationRunner initialAdmin(UserService users, @Value("${app.bootstrap-admin.username}") String username,
            @Value("${app.bootstrap-admin.password}") String password) {
        return arguments -> {
            if (users.bootstrapAdmin(username, password)) {
                LoggerFactory.getLogger(InitialAdminConfiguration.class).info("Cuenta ADMIN inicial creada.");
            } else {
                LoggerFactory.getLogger(InitialAdminConfiguration.class).info("Inicialización ADMIN omitida. Se conservaron las cuentas existentes.");
            }
        };
    }
}

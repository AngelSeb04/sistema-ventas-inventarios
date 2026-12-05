package com.angelseb.ventasinventarios;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;

@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class VentasInventariosApplication {

    public static void main(String[] args) {
        SpringApplication.run(VentasInventariosApplication.class, args);
    }
}

package com.orchestrix.auth;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

// Deliberately narrow scan: auth-service only needs the JWT + logging pieces
// of `common`, not the RabbitMQ topology (auth-service issues/validates
// tokens synchronously and never touches the event bus).
@SpringBootApplication(scanBasePackages = {
        "com.orchestrix.auth",
        "com.orchestrix.common.security",
        "com.orchestrix.common.logging"
})
public class AuthServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(AuthServiceApplication.class, args);
    }
}

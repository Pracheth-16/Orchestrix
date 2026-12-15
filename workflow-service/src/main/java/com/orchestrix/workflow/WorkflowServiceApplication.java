package com.orchestrix.workflow;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

// scanBasePackages="com.orchestrix" so this app also picks up shared beans
// from the `common` module (JwtTokenProvider, JwtProperties, RabbitTopologyConfig).
@SpringBootApplication(scanBasePackages = "com.orchestrix")
public class WorkflowServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(WorkflowServiceApplication.class, args);
    }
}

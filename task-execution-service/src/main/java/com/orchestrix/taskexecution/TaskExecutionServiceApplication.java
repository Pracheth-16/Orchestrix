package com.orchestrix.taskexecution;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication(scanBasePackages = "com.orchestrix")
public class TaskExecutionServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(TaskExecutionServiceApplication.class, args);
    }
}

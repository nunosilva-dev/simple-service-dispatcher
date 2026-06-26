package com.nsdev.service_dispatcher.app;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Spring Boot entry point for the service dispatcher executable application.
 */
@SpringBootApplication(scanBasePackages = "com.nsdev.service_dispatcher")
public class ServiceDispatcherApplication {

    /**
     * Starts the dispatcher application.
     *
     * @param args command-line arguments passed to Spring Boot
     */
    public static void main(String[] args) {
        SpringApplication.run(ServiceDispatcherApplication.class, args);
    }
}

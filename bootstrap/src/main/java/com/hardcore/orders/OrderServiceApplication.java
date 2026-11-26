package com.hardcore.orders;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Application entry point and composition root.
 *
 * <p>This is the only module that depends on every adapter. Wiring, configuration and
 * profiles live here so the other modules stay free of Spring. The component scan is
 * rooted at {@code com.hardcore.orders} so adapters in sibling modules are discovered.
 */
@SpringBootApplication
public class OrderServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(OrderServiceApplication.class, args);
    }
}

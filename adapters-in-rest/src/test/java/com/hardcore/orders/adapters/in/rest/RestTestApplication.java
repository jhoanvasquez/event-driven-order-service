package com.hardcore.orders.adapters.in.rest;

import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Configuration anchor for the web-slice tests. This module has no Spring Boot application of its
 * own (the real one lives in {@code bootstrap}), so {@code @WebMvcTest} needs one to find. Must be
 * {@code @SpringBootApplication} (not a bare {@code @SpringBootConfiguration}): the component scan it
 * brings is what lets the slice discover the controller and the exception handler. Test-scoped only.
 */
@SpringBootApplication
class RestTestApplication {}

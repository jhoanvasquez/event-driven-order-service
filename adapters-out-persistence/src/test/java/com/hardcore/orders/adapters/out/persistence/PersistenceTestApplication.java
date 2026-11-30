package com.hardcore.orders.adapters.out.persistence;

import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Configuration anchor for the persistence integration tests. This module has no Spring Boot
 * application of its own, so {@code @DataJpaTest} needs one to locate entities and Spring Data
 * repositories (via this package). Test-scoped only.
 */
@SpringBootApplication
class PersistenceTestApplication {}

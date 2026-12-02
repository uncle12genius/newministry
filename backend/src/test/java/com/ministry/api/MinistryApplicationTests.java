package com.ministry.api;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest
@ActiveProfiles("test")
@Testcontainers
@Disabled("Formal integration tests deferred to final integration module")
class MinistryApplicationTests {

    @Container
    @ServiceConnection
    static final MySQLContainer<?> MYSQL_CONTAINER = new MySQLContainer<>("mysql:8.4")
            .withDatabaseName("ministry_test")
            .withUsername("test_user")
            .withPassword("test_pass");

    @Test
    void contextLoads() {
        // Verifies Spring context, Flyway migrations, and Hibernate schema validation against MySQL.
    }
}

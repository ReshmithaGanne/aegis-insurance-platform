package com.aegis.eureka;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@DisplayName("Eureka Server Application Test")
class EurekaServerApplicationTest {

    @Test
    @DisplayName("Eureka server application context loads successfully")
    void contextLoads() {
        assertThat(true).isTrue();
    }
}

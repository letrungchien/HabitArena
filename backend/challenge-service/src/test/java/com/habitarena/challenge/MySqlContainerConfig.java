package com.habitarena.challenge;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.containers.MySQLContainer;

/**
 * MySQL 8.4 thật chạy trong Docker cho test tích hợp (cùng image với docker-compose).
 * Spring tự lấy URL/user/password của container nhờ @ServiceConnection.
 */
@TestConfiguration(proxyBeanMethods = false)
public class MySqlContainerConfig {

    @Bean
    @ServiceConnection
    MySQLContainer<?> mysqlContainer() {
        return new MySQLContainer<>("mysql:8.4").withDatabaseName("challenge_db");
    }
}

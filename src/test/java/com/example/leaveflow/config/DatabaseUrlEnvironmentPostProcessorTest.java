package com.example.leaveflow.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.mock.env.MockEnvironment;

class DatabaseUrlEnvironmentPostProcessorTest {

    private final DatabaseUrlEnvironmentPostProcessor processor = new DatabaseUrlEnvironmentPostProcessor();
    private final SpringApplication application = new SpringApplication();

    @Test
    void convertsRenderDatabaseUrl() {
        MockEnvironment environment = new MockEnvironment();
        environment.setProperty("DATABASE_URL",
                "postgres://leaveflow:s3cret@dpg-abc.oregon-postgres.render.com:5432/leaveflow");

        processor.postProcessEnvironment(environment, application);

        assertThat(environment.getProperty("spring.datasource.url"))
                .isEqualTo("jdbc:postgresql://dpg-abc.oregon-postgres.render.com:5432/leaveflow");
        assertThat(environment.getProperty("spring.datasource.username")).isEqualTo("leaveflow");
        assertThat(environment.getProperty("spring.datasource.password")).isEqualTo("s3cret");
    }

    @Test
    void decodesEncodedCredentials() {
        MockEnvironment environment = new MockEnvironment();
        environment.setProperty("DATABASE_URL", "postgres://user:p%40ss%3Aword@db.example.com/leaveflow");

        processor.postProcessEnvironment(environment, application);

        assertThat(environment.getProperty("spring.datasource.url"))
                .isEqualTo("jdbc:postgresql://db.example.com:5432/leaveflow");
        assertThat(environment.getProperty("spring.datasource.password")).isEqualTo("p@ss:word");
    }

    @Test
    void explicitDbUrlWins() {
        MockEnvironment environment = new MockEnvironment();
        environment.setProperty("DATABASE_URL", "postgres://user:pass@db.example.com/leaveflow");
        environment.setProperty("DB_URL", "jdbc:h2:mem:test");

        processor.postProcessEnvironment(environment, application);

        assertThat(environment.getProperty("spring.datasource.url")).isNull();
    }

    @Test
    void doesNothingWithoutDatabaseUrl() {
        MockEnvironment environment = new MockEnvironment();

        processor.postProcessEnvironment(environment, application);

        assertThat(environment.getProperty("spring.datasource.url")).isNull();
    }
}

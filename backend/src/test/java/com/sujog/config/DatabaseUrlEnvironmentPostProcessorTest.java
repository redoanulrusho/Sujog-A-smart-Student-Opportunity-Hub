package com.sujog.config;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;

class DatabaseUrlEnvironmentPostProcessorTest {

    private final DatabaseUrlEnvironmentPostProcessor processor = new DatabaseUrlEnvironmentPostProcessor();

    @Test
    void convertsARenderStyleUrlToJdbc() {
        var parsed = DatabaseUrlEnvironmentPostProcessor
                .convert("postgresql://sujog:s3cret@dpg-abc123-a.oregon-postgres.render.com:5432/sujog").orElseThrow();

        assertThat(parsed.jdbcUrl()).isEqualTo("jdbc:postgresql://dpg-abc123-a.oregon-postgres.render.com:5432/sujog");
        assertThat(parsed.user()).isEqualTo("sujog");
        assertThat(parsed.password()).isEqualTo("s3cret");
    }

    @Test
    void ignoresUrlsThatAreNotPostgres() {
        assertThat(DatabaseUrlEnvironmentPostProcessor.convert("mysql://u:p@host/db")).isEmpty();
        assertThat(DatabaseUrlEnvironmentPostProcessor.convert("not a url")).isEmpty();
    }

    @Test
    void setsTheDatasourceUrlButKeepsSeparatelyConfiguredCredentials() {
        MockEnvironment env = new MockEnvironment()
                .withProperty("DATABASE_URL", "postgres://fromurl:urlpass@db.internal/sujog")
                .withProperty("DB_PASSWORD", "explicit");

        processor.postProcessEnvironment(env, null);

        assertThat(env.getProperty("spring.datasource.url")).isEqualTo("jdbc:postgresql://db.internal/sujog");
        assertThat(env.getProperty("spring.datasource.username")).isEqualTo("fromurl");
        assertThat(env.containsProperty("spring.datasource.password")).isFalse();
    }

    @Test
    void doesNothingWhenDbUrlIsAlreadySet() {
        MockEnvironment env = new MockEnvironment()
                .withProperty("DATABASE_URL", "postgres://u:p@h/db")
                .withProperty("DB_URL", "jdbc:postgresql://other/db");

        processor.postProcessEnvironment(env, null);

        assertThat(env.containsProperty("spring.datasource.url")).isFalse();
    }
}

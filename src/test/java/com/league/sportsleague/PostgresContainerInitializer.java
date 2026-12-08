package com.league.sportsleague;

import org.springframework.boot.test.util.TestPropertyValues;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Gives every Spring test context its own database inside <b>one</b> PostgreSQL 17 container shared by the whole
 * test run, so the tests run on the same engine as production (no H2, no schema bent to its limits).
 *
 * <p>Why one container and many databases: a container per test class would cost several seconds each, and a single
 * shared database would let tests that change data (a corrected result, a new tie-break order) disturb each other.
 * A database is created in a fraction of a second, Flyway migrates it when the context starts, and Spring caches the
 * context, so a class gets the same isolation the per-class in-memory H2 databases used to give.
 *
 * <p>Use it with {@code @ContextConfiguration(initializers = PostgresContainerInitializer.class)}. The container is
 * stopped by Testcontainers' Ryuk when the JVM ends. Docker must be running.
 */
public class PostgresContainerInitializer implements ApplicationContextInitializer<ConfigurableApplicationContext> {

    private static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("postgres:17-alpine"));
    private static final AtomicInteger DATABASES = new AtomicInteger();

    static {
        POSTGRES.start();
    }

    @Override
    public void initialize(ConfigurableApplicationContext context) {
        String database = "test_" + DATABASES.incrementAndGet();
        createDatabase(database);
        TestPropertyValues.of(
                "spring.datasource.url=" + urlOf(database),
                "spring.datasource.username=" + POSTGRES.getUsername(),
                "spring.datasource.password=" + POSTGRES.getPassword(),
                "spring.datasource.driver-class-name=org.postgresql.Driver"
        ).applyTo(context);
    }

    private static void createDatabase(String name) {
        try (Connection connection = DriverManager.getConnection(
                     POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
             Statement statement = connection.createStatement()) {
            statement.execute("CREATE DATABASE " + name);
        } catch (SQLException e) {
            throw new IllegalStateException("Could not create the test database " + name, e);
        }
    }

    /** The container's JDBC URL with the database name swapped, keeping any query string. */
    private static String urlOf(String database) {
        return POSTGRES.getJdbcUrl().replaceFirst("/[^/?]+(\\?|$)", "/" + database + "$1");
    }
}

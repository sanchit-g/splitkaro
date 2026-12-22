package com.splitter;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.Network;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

import java.io.File;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The image that ships, built from the real Dockerfile and started beside a real MySQL. The
 * other tests run the classes; this one catches what only the packaging can break, such as a
 * file the container's user cannot read or a health check that never passes.
 */
@Testcontainers(disabledWithoutDocker = true)
class ImageIT {

    private static final String IMAGE = "splitter-backend:it";

    @BeforeAll
    static void buildImage() throws Exception {
        // The docker command rather than Testcontainers' own builder, so the dependency
        // layer comes from the same cache as an ordinary build.
        Process build = new ProcessBuilder("docker", "build", "--quiet", "--tag", IMAGE, ".")
                .directory(new File(".").getAbsoluteFile())
                .redirectErrorStream(true)
                .redirectOutput(ProcessBuilder.Redirect.INHERIT)
                .start();
        assertThat(build.waitFor(10, TimeUnit.MINUTES)).as("image build finished").isTrue();
        assertThat(build.exitValue()).as("image build exit code").isZero();
    }

    @Test
    @DisplayName("the image starts as a non-root user, migrates the database and reports healthy")
    void startsAndIsHealthy() throws Exception {
        try (Network network = Network.newNetwork();
             MySQLContainer mysql = new MySQLContainer("mysql:8.4").withNetwork(network).withNetworkAliases("db");
             GenericContainer<?> app = new GenericContainer<>(IMAGE).withNetwork(network)
                     .withEnv("DB_URL", "jdbc:mysql://db:3306/" + mysql.getDatabaseName())
                     .withEnv("DB_USERNAME", mysql.getUsername())
                     .withEnv("DB_PASSWORD", mysql.getPassword())
                     .withEnv("GOOGLE_CLIENT_ID", "image-test")
                     .withEnv("GOOGLE_CLIENT_SECRET", "image-test")
                     .withExposedPorts(8080)
                     // The Dockerfile's own HEALTHCHECK, which the deployment also waits on.
                     .waitingFor(Wait.forHealthcheck().withStartupTimeout(Duration.ofMinutes(2)))) {
            mysql.start();
            app.start();

            assertThat(app.execInContainer("id", "-un").getStdout().trim()).isEqualTo("app");

            HttpResponse<String> health = HttpClient.newHttpClient().send(
                    HttpRequest.newBuilder(URI.create("http://" + app.getHost() + ":" + app.getMappedPort(8080)
                            + "/actuator/health")).build(), HttpResponse.BodyHandlers.ofString());
            assertThat(health.statusCode()).isEqualTo(200);
            assertThat(health.body()).contains("\"status\":\"UP\"");
        }
    }
}

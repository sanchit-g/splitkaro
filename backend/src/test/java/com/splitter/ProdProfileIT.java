package com.splitter;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.net.URI;
import java.net.URLDecoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * What the {@code prod} profile changes, over a real socket: session cookies and forwarded
 * headers are handled by the servlet container, which MockMvc does not run.
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@ActiveProfiles("prod")
@Import(TestcontainersConfig.class)
@Testcontainers(disabledWithoutDocker = true)
class ProdProfileIT {

    @LocalServerPort
    int port;

    private final HttpClient http = HttpClient.newHttpClient(); // does not follow redirects

    @Test
    @DisplayName("behind the proxy, Google is told to come back to the public https address")
    void redirectUriIsThePublicOne() throws Exception {
        String location = signIn().headers().firstValue("Location").orElseThrow();

        assertThat(location).startsWith("https://accounts.google.com/");
        assertThat(URLDecoder.decode(location, StandardCharsets.UTF_8))
                .contains("redirect_uri=https://splitter.example.com/login/oauth2/code/google");
    }

    @Test
    @DisplayName("the session cookie is Secure, HttpOnly and SameSite=Lax")
    void sessionCookieIsLockedDown() throws Exception {
        String cookie = signIn().headers().allValues("Set-Cookie").stream()
                .filter(value -> value.startsWith("JSESSIONID=")).findFirst().orElseThrow();

        assertThat(cookie).contains("Secure").contains("HttpOnly").contains("SameSite=Lax");
    }

    @Test
    @DisplayName("the API description and Swagger UI are gone")
    void noApiMap() throws Exception {
        assertThat(get("/v3/api-docs").statusCode()).isEqualTo(404);
        assertThat(get("/swagger-ui.html").statusCode()).isEqualTo(404);
        assertThat(get("/swagger-ui/index.html").statusCode()).isEqualTo(404);
    }

    @Test
    @DisplayName("health says only whether it is up")
    void healthHasNoDetails() throws Exception {
        assertThat(get("/actuator/health").body()).contains("\"status\":\"UP\"").doesNotContain("details", "MySQL");
        assertThat(get("/actuator/info").statusCode()).isEqualTo(404);
    }

    /** Starts the Google flow as nginx would pass it on. Google itself is never called. */
    private HttpResponse<String> signIn() throws Exception {
        return http.send(request("/oauth2/authorization/google")
                .header("X-Forwarded-Proto", "https")
                .header("X-Forwarded-Host", "splitter.example.com").build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> get(String path) throws Exception {
        return http.send(request(path).build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpRequest.Builder request(String path) {
        return HttpRequest.newBuilder(URI.create("http://localhost:" + port + path));
    }
}

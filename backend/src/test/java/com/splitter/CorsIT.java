package com.splitter;

import com.splitter.application.port.UserRepository;
import com.splitter.domain.user.User;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Testcontainers;

import static com.splitter.TestPrincipals.principalFor;
import static com.splitter.TestPrincipals.signUp;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oidcLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;

/**
 * CORS stays off. The browser already stops one site reading another's responses, and CORS
 * headers are how a server lifts that. The app is served from a single origin and has nothing
 * to lift, so this fails the build if anyone adds a permissive configuration.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfig.class)
@Testcontainers(disabledWithoutDocker = true)
class CorsIT {

    private static final String ELSEWHERE = "https://evil.example";

    @Autowired
    MockMvc mvc;

    @Autowired
    UserRepository users;

    @Test
    @DisplayName("a preflight from another origin is given no permission")
    void preflightIsNotAllowed() throws Exception {
        mvc.perform(options("/api/groups").header(HttpHeaders.ORIGIN, ELSEWHERE)
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
                .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN))
                .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS));
    }

    @Test
    @DisplayName("a signed-in read from another origin carries nothing that lets its script see it")
    void responseIsNotReadableElsewhere() throws Exception {
        User asha = signUp(users, "Asha");
        mvc.perform(get("/api/groups").header(HttpHeaders.ORIGIN, ELSEWHERE)
                        .with(oidcLogin().oidcUser(principalFor(asha))))
                .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
    }
}

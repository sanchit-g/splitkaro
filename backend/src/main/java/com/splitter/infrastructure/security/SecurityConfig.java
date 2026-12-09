package com.splitter.infrastructure.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.logout.HttpStatusReturningLogoutSuccessHandler;

/**
 * Sign-in is handled entirely on the server: Spring runs the Google flow and the browser
 * ends up with an httpOnly session cookie. No token is ever handed to JavaScript, so an XSS
 * bug in the frontend cannot walk off with one.
 *
 * <p>{@code /api/**} answers an unauthenticated call with 401 rather than redirecting to
 * Google, because a redirect is useless to a fetch() and confusing to debug.
 */
@Configuration
@EnableWebSecurity
class SecurityConfig {

    private final String loginSuccessUrl;

    SecurityConfig(@Value("${app.security.login-success-url}") String loginSuccessUrl) {
        this.loginSuccessUrl = loginSuccessUrl;
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, AppOidcUserService oidcUserService)
            throws Exception {
        http
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/health", "/actuator/info").permitAll()
                        .requestMatchers("/v3/api-docs/**", "/swagger-ui.html", "/swagger-ui/**").permitAll()
                        .requestMatchers("/api/public/**").permitAll()
                        .requestMatchers("/api/**").authenticated()
                        // Everything else is the sign-in flow itself, or is served by the
                        // frontend rather than by Spring. Application endpoints live under
                        // /api/** and are covered above.
                        .anyRequest().permitAll())
                .oauth2Login(oauth -> oauth
                        .userInfoEndpoint(userInfo -> userInfo.oidcUserService(oidcUserService))
                        .defaultSuccessUrl(loginSuccessUrl, true))
                .logout(logout -> logout
                        .logoutUrl("/api/logout")
                        .logoutSuccessHandler(new HttpStatusReturningLogoutSuccessHandler(HttpStatus.NO_CONTENT))
                        .deleteCookies("JSESSIONID"))
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .csrf(csrf -> csrf.spa())
                .httpBasic(basic -> basic.disable())
                .formLogin(form -> form.disable());
        return http.build();
    }
}

package com.splitter.infrastructure;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * The clock the application reads. A bean rather than calls to {@code Instant.now()} so that
 * anything time-dependent can be tested by handing it a fixed clock.
 */
@Configuration
class TimeConfig {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}

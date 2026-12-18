package com.splitter.infrastructure;

import com.splitter.domain.settlement.DebtSimplifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** The domain has no Spring in it, so its stateless services are declared as beans here. */
@Configuration
class SettlementConfig {

    @Bean
    DebtSimplifier debtSimplifier() {
        return new DebtSimplifier();
    }
}

package com.splitter.infrastructure;

import com.splitter.domain.split.EqualSplitStrategy;
import com.splitter.domain.split.ExactSplitStrategy;
import com.splitter.domain.split.PercentageSplitStrategy;
import com.splitter.domain.split.SharesSplitStrategy;
import com.splitter.domain.split.SplitCalculator;
import com.splitter.domain.split.SplitStrategy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * Wires the split strategies. The domain stays free of Spring, so the beans are declared
 * here; the calculator receives every {@link SplitStrategy} bean, so a new split type is a
 * new class and one bean method, with no change to the calculator or the service.
 */
@Configuration
class SplitConfig {

    @Bean
    SplitStrategy equalSplitStrategy() {
        return new EqualSplitStrategy();
    }

    @Bean
    SplitStrategy exactSplitStrategy() {
        return new ExactSplitStrategy();
    }

    @Bean
    SplitStrategy percentageSplitStrategy() {
        return new PercentageSplitStrategy();
    }

    @Bean
    SplitStrategy sharesSplitStrategy() {
        return new SharesSplitStrategy();
    }

    @Bean
    SplitCalculator splitCalculator(List<SplitStrategy> strategies) {
        return new SplitCalculator(strategies);
    }
}

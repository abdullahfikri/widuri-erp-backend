package id.my.mfikriproject.widuri.erp.core.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration
public class TimeConfig {

    /**
     * Single source of "now" for the application, so services that resolve the current
     * date can be driven by a fixed clock in tests. Always UTC — callers that need a
     * wall-clock date apply their own zone.
     */
    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }
}

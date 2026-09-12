package id.my.mfikriproject.widuri.erp.modules.integration.config;

import org.springframework.beans.factory.config.ConfigurableBeanFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Scope;
import org.springframework.web.client.RestClient;

/**
 * Provides a {@link RestClient.Builder} for the e-commerce adapters. Prototype-scoped so each
 * adapter's {@code .baseUrl(...).build()} mutates only its own builder, and declared here
 * rather than relying on Spring Boot's web-only auto-config so the adapters also wire in a
 * non-web ({@code webEnvironment = NONE}) test context.
 */
@Configuration
public class IntegrationConfig {

    @Bean
    @Scope(ConfigurableBeanFactory.SCOPE_PROTOTYPE)
    public RestClient.Builder restClientBuilder() {
        return RestClient.builder();
    }
}

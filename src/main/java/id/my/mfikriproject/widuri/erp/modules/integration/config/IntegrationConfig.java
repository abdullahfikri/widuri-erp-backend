package id.my.mfikriproject.widuri.erp.modules.integration.config;

import org.springframework.beans.factory.config.ConfigurableBeanFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Scope;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Duration;

/**
 * Provides a {@link RestClient.Builder} for the e-commerce adapters. Prototype-scoped so each
 * adapter's {@code .baseUrl(...).build()} mutates only its own builder, and declared here
 * rather than relying on Spring Boot's web-only auto-config so the adapters also wire in a
 * non-web ({@code webEnvironment = NONE}) test context.
 */
@Configuration
public class IntegrationConfig {

    // The stock sync runs on the checkout thread right after commit, so a marketplace that
    // hangs must give up quickly rather than hold the cashier's response.
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(2);
    private static final Duration READ_TIMEOUT = Duration.ofSeconds(3);

    @Bean
    @Scope(ConfigurableBeanFactory.SCOPE_PROTOTYPE)
    public RestClient.Builder restClientBuilder() {
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build());
        requestFactory.setReadTimeout(READ_TIMEOUT);

        return RestClient.builder().requestFactory(requestFactory);
    }
}

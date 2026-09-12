package id.my.mfikriproject.widuri.erp.modules.integration;

import id.my.mfikriproject.widuri.erp.modules.integration.dto.OrderPayload;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class EcommerceIntegrationTest {

    @Test
    void interface_isSealed_andPermitsBothAdapters() {
        assertThat(EcommerceIntegration.class.isSealed()).isTrue();
        assertThat(EcommerceIntegration.class.getPermittedSubclasses())
                .extracting(Class::getSimpleName)
                .containsExactlyInAnyOrder("ShopeeAdapter", "TokopediaAdapter");
    }

    @Test
    void adapters_implementInterface_andProcessIncomingOrderRunsWithoutThrowing() {
        assertThat(EcommerceIntegration.class).isAssignableFrom(ShopeeAdapter.class);
        assertThat(EcommerceIntegration.class).isAssignableFrom(TokopediaAdapter.class);

        RestClient.Builder builder = RestClient.builder();
        List<EcommerceIntegration> adapters = List.of(
                new ShopeeAdapter(builder, "http://localhost:9999"),
                new TokopediaAdapter(builder, "http://localhost:9999"));

        for (EcommerceIntegration adapter : adapters) {
            adapter.processIncomingOrder(new OrderPayload("ORD-1", "SKU-001", 2));
        }
    }
}

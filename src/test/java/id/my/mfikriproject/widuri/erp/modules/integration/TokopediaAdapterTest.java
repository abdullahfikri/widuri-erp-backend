package id.my.mfikriproject.widuri.erp.modules.integration;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;

class TokopediaAdapterTest {

    private static final String BASE_URL = "http://localhost:9999";

    @Test
    void pushStockUpdate_postsToStockUpdateEndpoint() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        TokopediaAdapter adapter = new TokopediaAdapter(builder, BASE_URL);

        server.expect(requestTo(BASE_URL + "/stock-update"))
                .andExpect(jsonPath("$.sku").value("SKU-1"))
                .andExpect(jsonPath("$.currentStock").value(5))
                .andRespond(withStatus(HttpStatus.NO_CONTENT));

        adapter.pushStockUpdate("SKU-1", 5);

        server.verify();
    }

    @Test
    void pushStockUpdate_serverError_throws() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        TokopediaAdapter adapter = new TokopediaAdapter(builder, BASE_URL);

        server.expect(requestTo(BASE_URL + "/stock-update"))
                .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));

        assertThatThrownBy(() -> adapter.pushStockUpdate("SKU-1", 5))
                .isInstanceOf(RestClientResponseException.class);
    }
}

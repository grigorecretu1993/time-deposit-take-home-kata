package org.ikigaidigital.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class TimeDepositHttpIT extends AbstractPostgresIT {

    @LocalServerPort
    private int port;

    @Autowired
    private TestRestTemplate http;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void getReturnsAnEmptyArrayWhenThereAreNoDeposits() throws Exception {
        ResponseEntity<String> response = http.getForEntity(apiUrl(), String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(objectMapper.readTree(response.getBody()).isArray()).isTrue();
        assertThat(objectMapper.readTree(response.getBody())).isEmpty();
    }

    @Test
    void postUpdatesBalancesAndSubsequentGetIncludesUnchangedWithdrawals() throws Exception {
        jdbc.update("""
                INSERT INTO time_deposits (id, plan_type, days, balance) VALUES
                    (1, 'basic', 31, 1000.00),
                    (2, 'basic', 30, 1000.00),
                    (3, 'student', 365, 1000.00),
                    (4, 'student', 366, 1000.00),
                    (5, 'premium', 45, 1000.00),
                    (6, 'premium', 46, 1000.00)
                """);
        jdbc.update("""
                INSERT INTO withdrawals (id, time_deposit_id, amount, date)
                VALUES (1, 1, 25.50, DATE '2026-11-15')
                """);

        assertDeposits("1000.00", "1000.00", "1000.00", "1000.00", "1000.00", "1000.00");
        ResponseEntity<Void> update = http.postForEntity(
                apiUrl() + "/update-balances", null, Void.class);

        assertThat(update.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(update.getBody()).isNull();
        assertDeposits("1000.83", "1000.00", "1002.50", "1000.00", "1000.00", "1004.17");
    }

    @Test
    void generatedOpenApiContainsExactlyTheTwoBusinessOperations() throws Exception {
        ResponseEntity<String> response = http.getForEntity(
                "http://localhost:" + port + "/v3/api-docs", String.class);
        JsonNode document = objectMapper.readTree(response.getBody());
        JsonNode paths = document.get("paths");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(fieldNames(paths))
                .isEqualTo(Set.of("/api/time-deposits", "/api/time-deposits/update-balances"));
        assertThat(paths.get("/api/time-deposits").has("get")).isTrue();
        assertThat(paths.get("/api/time-deposits").size()).isOne();
        assertThat(paths.get("/api/time-deposits/update-balances").has("post")).isTrue();
        assertThat(paths.get("/api/time-deposits/update-balances").size()).isOne();
        assertThat(paths.get("/api/time-deposits").get("get").get("responses").has("200"))
                .isTrue();
        assertThat(paths.get("/api/time-deposits/update-balances").get("post")
                .get("responses").has("204")).isTrue();
        JsonNode getOperation = paths.get("/api/time-deposits").get("get");
        JsonNode updateOperation = paths.get("/api/time-deposits/update-balances").get("post");
        JsonNode schemas = document.get("components").get("schemas");
        assertThat(fieldNames(schemas.get("TimeDepositResponse").get("properties")))
                .containsExactlyInAnyOrder("id", "planType", "balance", "days", "withdrawals");
        assertThat(fieldNames(schemas.get("WithdrawalResponse").get("properties")))
                .containsExactlyInAnyOrder("id", "timeDepositId", "amount", "date");
        JsonNode responseMediaType = getOperation.get("responses").get("200").get("content")
                .get("application/json");
        assertThat(responseMediaType.has("example") || responseMediaType.has("examples")).isTrue();
        assertThat(updateOperation.has("requestBody")).isFalse();
        assertThat(responseMediaType.path("schema").path("type").asText()).isEqualTo("array");
        assertThat(schemas.path("TimeDepositResponse").path("properties").path("balance")
                .path("type").asText()).isEqualTo("number");
        assertThat(schemas.path("WithdrawalResponse").path("properties").path("date")
                .path("format").asText()).isEqualTo("date");
    }

    @Test
    void swaggerUiIsReachableAndSpeculativeOperationsAreAbsent() {
        ResponseEntity<String> swagger = http.getForEntity(
                "http://localhost:" + port + "/swagger-ui.html", String.class);
        ResponseEntity<String> create = http.postForEntity(apiUrl(), null, String.class);
        ResponseEntity<String> getUpdate = http.exchange(
                apiUrl() + "/update-balances", HttpMethod.GET, null, String.class);

        assertThat(swagger.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(swagger.getBody()).contains("Swagger UI");
        assertThat(create.getStatusCode()).isEqualTo(HttpStatus.METHOD_NOT_ALLOWED);
        assertThat(getUpdate.getStatusCode()).isEqualTo(HttpStatus.METHOD_NOT_ALLOWED);
    }

    private String apiUrl() {
        return "http://localhost:" + port + "/api/time-deposits";
    }

    private void assertDeposits(String... balances) throws Exception {
        String expected = """
                [
                  {"id":1,"planType":"basic","days":31,"balance":%s,"withdrawals":[
                    {"id":1,"timeDepositId":1,"amount":25.50,"date":"2026-11-15"}]},
                  {"id":2,"planType":"basic","days":30,"balance":%s,"withdrawals":[]},
                  {"id":3,"planType":"student","days":365,"balance":%s,"withdrawals":[]},
                  {"id":4,"planType":"student","days":366,"balance":%s,"withdrawals":[]},
                  {"id":5,"planType":"premium","days":45,"balance":%s,"withdrawals":[]},
                  {"id":6,"planType":"premium","days":46,"balance":%s,"withdrawals":[]}
                ]
                """.formatted((Object[]) balances);
        ResponseEntity<String> response = http.getForEntity(apiUrl(), String.class);
        var reader = objectMapper.reader().with(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(reader.readTree(response.getBody())).isEqualTo(reader.readTree(expected));
    }

    private static Set<String> fieldNames(JsonNode node) {
        Set<String> names = new HashSet<>();
        node.fieldNames().forEachRemaining(names::add);
        return names;
    }
}

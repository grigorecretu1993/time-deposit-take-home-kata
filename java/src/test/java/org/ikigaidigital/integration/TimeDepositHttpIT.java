package org.ikigaidigital.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.math.BigDecimal;
import java.time.LocalDate;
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

        JsonNode before = objectMapper.readTree(http.getForObject(apiUrl(), String.class));
        assertThat(before).hasSize(6);
        for (JsonNode deposit : before) {
            assertThat(deposit.get("balance").decimalValue()).isEqualByComparingTo("1000.00");
        }
        ResponseEntity<Void> update = http.postForEntity(
                apiUrl() + "/update-balances", null, Void.class);
        ResponseEntity<String> get = http.getForEntity(apiUrl(), String.class);
        JsonNode deposits = objectMapper.readTree(get.getBody());

        assertThat(update.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(update.getBody()).isNull();
        assertThat(get.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(deposits).hasSize(6);
        for (int i = 0; i < deposits.size(); i++) {
            assertThat(deposits.get(i).get("id").intValue()).isEqualTo(i + 1);
            assertThat(deposits.get(i).get("planType")).isEqualTo(before.get(i).get("planType"));
            assertThat(deposits.get(i).get("days")).isEqualTo(before.get(i).get("days"));
            assertThat(deposits.get(i).get("withdrawals")).isEqualTo(before.get(i).get("withdrawals"));
            if (i > 0) {
                assertThat(deposits.get(i).get("withdrawals")).isEmpty();
            }
        }
        assertThat(fieldNames(deposits.get(0)))
                .containsExactlyInAnyOrder("id", "planType", "balance", "days", "withdrawals");
        assertThat(deposits.get(0).get("balance").decimalValue())
                .isEqualByComparingTo("1000.83");
        assertThat(deposits.get(1).get("balance").decimalValue())
                .isEqualByComparingTo("1000.00");
        assertThat(deposits.get(2).get("balance").decimalValue())
                .isEqualByComparingTo("1002.50");
        assertThat(deposits.get(3).get("balance").decimalValue())
                .isEqualByComparingTo("1000.00");
        assertThat(deposits.get(4).get("balance").decimalValue())
                .isEqualByComparingTo("1000.00");
        assertThat(deposits.get(5).get("balance").decimalValue())
                .isEqualByComparingTo("1004.17");
        JsonNode withdrawal = deposits.get(0).get("withdrawals").get(0);
        assertThat(withdrawal.get("id").intValue()).isEqualTo(1);
        assertThat(withdrawal.get("timeDepositId").intValue()).isEqualTo(1);
        assertThat(withdrawal.get("amount").decimalValue()).isEqualByComparingTo("25.50");
        assertThat(withdrawal.get("date").asText()).isEqualTo("2026-11-15");
        assertThat(jdbc.queryForObject(
                "SELECT amount FROM withdrawals WHERE id = 1", BigDecimal.class))
                .isEqualByComparingTo("25.50");
        assertThat(jdbc.queryForObject(
                "SELECT date FROM withdrawals WHERE id = 1", LocalDate.class))
                .isEqualTo(LocalDate.of(2026, 11, 15));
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

    private static Set<String> fieldNames(JsonNode node) {
        Set<String> names = new HashSet<>();
        node.fieldNames().forEachRemaining(names::add);
        return names;
    }
}

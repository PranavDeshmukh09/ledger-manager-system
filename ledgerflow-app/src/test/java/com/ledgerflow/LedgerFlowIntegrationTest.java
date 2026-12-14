package com.ledgerflow;

import com.fasterxml.jackson.databind.JsonNode;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

class LedgerFlowIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    void enforcesTenantIsolationBetweenOrganizations() {
        JsonNode tenantA = registerTenant("Alpha Holdings", "alpha-" + shortId(), "USD", "admin@alpha.test");
        JsonNode tenantB = registerTenant("Beta Logistics", "beta-" + shortId(), "USD", "admin@beta.test");

        String tokenA = tenantA.get("accessToken").asText();
        String treasuryB = tenantB.get("treasuryAccountId").asText();

        ResponseEntity<JsonNode> getForeignAccount = exchange(
                "/api/v1/accounts/" + treasuryB,
                HttpMethod.GET,
                tokenA,
                null,
                null
        );
        assertThat(getForeignAccount.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void handlesConcurrentTransfersWithoutNegativeBalanceAndSupportsIdempotencyReplay() throws Exception {
        JsonNode tenant = registerTenant("Concurrency Corp", "conc-" + shortId(), "USD", "admin@conc.test");
        String token = tenant.get("accessToken").asText();

        UUID walletA = createAccount(token, "Wallet A", "WALLET", "USD", null);
        UUID walletB = createAccount(token, "Wallet B", "WALLET", "USD", null);

        ResponseEntity<JsonNode> depositRes = exchange(
                "/api/v1/transactions/deposit",
                HttpMethod.POST,
                token,
                "dep-" + shortId(),
                Map.of(
                        "destinationAccountId", walletA.toString(),
                        "amount", "100.00",
                        "currency", "USD",
                        "reference", "initial-fund",
                        "description", "Seed balance"
                )
        );
        assertThat(depositRes.getStatusCode()).isEqualTo(HttpStatus.CREATED);

        String replayKey = "replay-" + shortId();
        Map<String, Object> replayBody = Map.of(
                "sourceAccountId", walletA.toString(),
                "destinationAccountId", walletB.toString(),
                "amount", "20.00",
                "currency", "USD",
                "reference", "replay-ref",
                "description", "Idempotent transfer"
        );
        ResponseEntity<JsonNode> first = exchange(
                "/api/v1/transactions/transfer", HttpMethod.POST, token, replayKey, replayBody
        );
        ResponseEntity<JsonNode> second = exchange(
                "/api/v1/transactions/transfer", HttpMethod.POST, token, replayKey, replayBody
        );
        assertThat(first.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(second.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(second.getBody().get("data").get("transactionGroupId").asText())
                .isEqualTo(first.getBody().get("data").get("transactionGroupId").asText());

        Map<String, Object> mutatedBody = Map.of(
                "sourceAccountId", walletA.toString(),
                "destinationAccountId", walletB.toString(),
                "amount", "30.00",
                "currency", "USD",
                "reference", "replay-ref",
                "description", "Idempotent transfer"
        );
        ResponseEntity<JsonNode> conflict = exchange(
                "/api/v1/transactions/transfer", HttpMethod.POST, token, replayKey, mutatedBody
        );
        assertThat(conflict.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);

        int threads = 8;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch startGate = new CountDownLatch(1);
        List<Callable<HttpStatus>> tasks = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            String key = "conc-tx-" + i + "-" + shortId();
            tasks.add(() -> {
                startGate.await();
                ResponseEntity<JsonNode> res = exchange(
                        "/api/v1/transactions/transfer",
                        HttpMethod.POST,
                        token,
                        key,
                        Map.of(
                                "sourceAccountId", walletA.toString(),
                                "destinationAccountId", walletB.toString(),
                                "amount", "20.00",
                                "currency", "USD",
                                "reference", key,
                                "description", "Concurrent debit"
                        )
                );
                return HttpStatus.valueOf(res.getStatusCode().value());
            });
        }
        List<Future<HttpStatus>> futures = new ArrayList<>();
        for (Callable<HttpStatus> task : tasks) {
            futures.add(pool.submit(task));
        }
        startGate.countDown();

        int succeeded = 0;
        for (Future<HttpStatus> future : futures) {
            if (future.get() == HttpStatus.CREATED) {
                succeeded++;
            }
        }
        pool.shutdown();

        assertThat(succeeded).isLessThanOrEqualTo(4);
        BigDecimal balanceA = getAccountBalance(token, walletA);
        BigDecimal balanceB = getAccountBalance(token, walletB);
        assertThat(balanceA).isGreaterThanOrEqualTo(BigDecimal.ZERO);
        assertThat(balanceA.add(balanceB)).isEqualByComparingTo("100.0000");
    }

    @Test
    void processesExpenseWorkflowAndPersistsRabbitMqAuditLogsAndReconciles() {
        String slug = "exp-" + shortId();
        JsonNode tenant = registerTenant("Expense Labs", slug, "USD", "admin@exp.test");
        String adminToken = tenant.get("accessToken").asText();

        createUser(adminToken, "manager@exp.test", "Maya Patel", "Password123!", "MANAGER");
        createUser(adminToken, "member@exp.test", "Dev Kapoor", "Password123!", "MEMBER");

        String managerToken = login(slug, "manager@exp.test", "Password123!");
        String memberToken = login(slug, "member@exp.test", "Password123!");

        UUID budgetAccount = createAccount(adminToken, "Engineering Budget", "DEPARTMENT_BUDGET", "USD", "20000.00");
        UUID clearingAccount = createAccount(adminToken, "Vendor Clearing", "VENDOR_CLEARING", "USD", null);

        exchange(
                "/api/v1/transactions/deposit",
                HttpMethod.POST,
                adminToken,
                "seed-budget-" + shortId(),
                Map.of(
                        "destinationAccountId", budgetAccount.toString(),
                        "amount", "15000.00",
                        "currency", "USD",
                        "reference", "q4-budget",
                        "description", "Budget funding"
                )
        );

        ResponseEntity<JsonNode> autoExpense = exchange(
                "/api/v1/expenses",
                HttpMethod.POST,
                memberToken,
                null,
                Map.of(
                        "sourceAccountId", budgetAccount.toString(),
                        "clearingAccountId", clearingAccount.toString(),
                        "amount", "1000.00",
                        "currency", "USD",
                        "category", "INFRA",
                        "description", "Monthly servers"
                )
        );
        assertThat(autoExpense.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(autoExpense.getBody().get("data").get("status").asText()).isEqualTo("SETTLED");

        ResponseEntity<JsonNode> highExpense = exchange(
                "/api/v1/expenses",
                HttpMethod.POST,
                memberToken,
                null,
                Map.of(
                        "sourceAccountId", budgetAccount.toString(),
                        "clearingAccountId", clearingAccount.toString(),
                        "amount", "7500.00",
                        "currency", "USD",
                        "category", "HARDWARE",
                        "description", "Cluster nodes"
                )
        );
        assertThat(highExpense.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(highExpense.getBody().get("data").get("status").asText()).isEqualTo("PENDING_APPROVAL");
        String pendingId = highExpense.getBody().get("data").get("id").asText();

        ResponseEntity<JsonNode> memberReviewAttempt = exchange(
                "/api/v1/expenses/" + pendingId + "/review",
                HttpMethod.POST,
                memberToken,
                null,
                Map.of("decision", "APPROVE")
        );
        assertThat(memberReviewAttempt.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);

        ResponseEntity<JsonNode> managerApproval = exchange(
                "/api/v1/expenses/" + pendingId + "/review",
                HttpMethod.POST,
                managerToken,
                null,
                Map.of("decision", "APPROVE")
        );
        assertThat(managerApproval.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(managerApproval.getBody().get("data").get("status").asText()).isEqualTo("SETTLED");

        Awaitility.await()
                .atMost(Duration.ofSeconds(10))
                .untilAsserted(() -> {
                    ResponseEntity<JsonNode> auditRes = exchange(
                            "/api/v1/audit-logs", HttpMethod.GET, adminToken, null, null
                    );
                    assertThat(auditRes.getStatusCode()).isEqualTo(HttpStatus.OK);
                    JsonNode content = auditRes.getBody().get("data").get("content");
                    assertThat(content.size()).isGreaterThanOrEqualTo(3);
                });

        ResponseEntity<JsonNode> recon = exchange(
                "/api/v1/admin/reconciliation", HttpMethod.GET, adminToken, null, null
        );
        assertThat(recon.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(recon.getBody().get("data").get("healthy").asBoolean()).isTrue();
        assertThat(recon.getBody().get("data").get("discrepancyCount").asLong()).isZero();
    }

    private JsonNode registerTenant(String name, String slug, String currency, String email) {
        ResponseEntity<JsonNode> response = exchange(
                "/api/v1/auth/register-tenant",
                HttpMethod.POST,
                null,
                null,
                Map.of(
                        "tenantName", name,
                        "slug", slug,
                        "currency", currency,
                        "adminFullName", "Admin User",
                        "adminEmail", email,
                        "password", "Password123!"
                )
        );
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return response.getBody().get("data");
    }

    private void createUser(String adminToken, String email, String fullName, String password, String role) {
        ResponseEntity<JsonNode> response = exchange(
                "/api/v1/users",
                HttpMethod.POST,
                adminToken,
                null,
                Map.of(
                        "email", email,
                        "fullName", fullName,
                        "password", password,
                        "role", role
                )
        );
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    }

    private String login(String slug, String email, String password) {
        ResponseEntity<JsonNode> response = exchange(
                "/api/v1/auth/login",
                HttpMethod.POST,
                null,
                null,
                Map.of("tenantSlug", slug, "email", email, "password", password)
        );
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        return response.getBody().get("data").get("accessToken").asText();
    }

    private UUID createAccount(String token, String name, String type, String currency, String monthlyCap) {
        Map<String, Object> body = new java.util.HashMap<>();
        body.put("name", name);
        body.put("accountType", type);
        body.put("currency", currency);
        if (monthlyCap != null) {
            body.put("monthlySpendCap", monthlyCap);
        }
        ResponseEntity<JsonNode> response = exchange("/api/v1/accounts", HttpMethod.POST, token, null, body);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return UUID.fromString(response.getBody().get("data").get("id").asText());
    }

    private BigDecimal getAccountBalance(String token, UUID accountId) {
        ResponseEntity<JsonNode> response = exchange(
                "/api/v1/accounts/" + accountId, HttpMethod.GET, token, null, null
        );
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        return new BigDecimal(response.getBody().get("data").get("balance").asText());
    }

    private ResponseEntity<JsonNode> exchange(
            String path,
            HttpMethod method,
            String bearerToken,
            String idempotencyKey,
            Object body
    ) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (bearerToken != null) {
            headers.setBearerAuth(bearerToken);
        }
        if (idempotencyKey != null) {
            headers.set("Idempotency-Key", idempotencyKey);
        }
        HttpEntity<Object> entity = new HttpEntity<>(body, headers);
        return restTemplate.exchange(path, method, entity, JsonNode.class);
    }

    private String shortId() {
        return UUID.randomUUID().toString().substring(0, 8);
    }
}

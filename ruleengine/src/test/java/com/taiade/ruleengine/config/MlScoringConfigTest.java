package com.taiade.ruleengine.config;

import com.sun.net.httpserver.HttpServer;
import com.taiade.ruleengine.domain.model.CaseData;
import com.taiade.ruleengine.domain.model.LoanPurpose;
import com.taiade.ruleengine.domain.model.LoanType;
import com.taiade.ruleengine.domain.scoring.ApprovalModel.ModelScore;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Exercises the real HTTP client (not MockRestServiceServer, which bypasses it) against a real local server.
 *
 * <p>Regression test: the JDK client's default HTTP/2 upgrade attempt ("Upgrade: h2c") made uvicorn lose the
 * request body, so every score request failed with 422 and every decision fell back to REVIEW.
 */
class MlScoringConfigTest {

    private HttpServer server;
    private final AtomicReference<String> upgradeHeader = new AtomicReference<>();
    private final AtomicReference<String> body = new AtomicReference<>();

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/v1/score", exchange -> {
            upgradeHeader.set(exchange.getRequestHeaders().getFirst("Upgrade"));
            body.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] response = "{\"modelVersion\":\"m1\",\"approvalProbability\":0.8,\"threshold\":0.5}"
                    .getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, response.length);
            exchange.getResponseBody().write(response);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    @Test
    void sendsBodyOverPlainHttp11WithoutUpgradeHeader() {
        String url = "http://127.0.0.1:" + server.getAddress().getPort();
        CaseData application = CaseData.builder()
                .income(90_000).requestedAmount(200_000).propertyValue(250_000).debtToIncome(0.3)
                .loanTermMonths(360).loanType(LoanType.CONVENTIONAL).loanPurpose(LoanPurpose.REFINANCE).build();

        Optional<ModelScore> score = MlScoringConfig.httpApprovalModel(url, 2_000, new SimpleMeterRegistry())
                .score(application);

        assertEquals(Optional.of(new ModelScore("m1", 0.8)), score);
        assertNull(upgradeHeader.get(), "client must not attempt an HTTP/2 upgrade");
        assertTrue(body.get().contains("\"loanAmount\":200000"), "request body must arrive: " + body.get());
    }
}

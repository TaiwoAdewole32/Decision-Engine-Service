package com.taiade.ruleengine.scoring;

import com.taiade.ruleengine.domain.model.CaseData;
import com.taiade.ruleengine.domain.model.EmploymentStatus;
import com.taiade.ruleengine.domain.model.LoanPurpose;
import com.taiade.ruleengine.domain.model.LoanType;
import com.taiade.ruleengine.domain.scoring.ApprovalModel.ModelScore;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.http.client.MockClientHttpRequest;
import org.springframework.test.web.client.ExpectedCount;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.json.JsonMapper;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class HttpApprovalModelTest {

    private static final String SCORE_URL = "http://ml/v1/score";
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private static final CaseData APPLICATION = CaseData.builder()
            .applicantId("a").age(35).income(96_000).creditScore(750).debtToIncome(0.25).hasLatePayments(false)
            .requestedAmount(280_000).propertyValue(350_000).loanTermMonths(360)
            .loanPurpose(LoanPurpose.HOME_PURCHASE).loanType(LoanType.CONVENTIONAL)
            .employmentStatus(EmploymentStatus.EMPLOYED).build();

    private MockRestServiceServer server;
    private SimpleMeterRegistry meters;
    private HttpApprovalModel model;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        meters = new SimpleMeterRegistry();
        CircuitBreaker breaker = CircuitBreaker.of("test", CircuitBreakerConfig.custom()
                .slidingWindowSize(2).minimumNumberOfCalls(2).failureRateThreshold(50)
                .waitDurationInOpenState(Duration.ofMinutes(5)).build());
        model = new HttpApprovalModel(builder.baseUrl("http://ml").build(), breaker, meters);
    }

    private double fallbackCount() {
        return meters.counter("fairloan.ml.fallback").count();
    }

    @Test
    void parsesScore() {
        server.expect(requestTo(SCORE_URL)).andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("""
                        {"modelVersion":"hmda-de-2023-lgbm-abc","approvalProbability":0.91,"threshold":0.5}
                        """, MediaType.APPLICATION_JSON));

        assertEquals(Optional.of(new ModelScore("hmda-de-2023-lgbm-abc", 0.91)), model.score(APPLICATION));
        assertEquals(0, fallbackCount());
        server.verify();
    }

    /** Contract with services/ml-service: the request has exactly the keys of the shared example file. */
    @Test
    void requestMatchesSharedContract() throws Exception {
        Map<?, ?> expected = JSON.readValue(Files.readString(contractFile()), Map.class);
        server.expect(requestTo(SCORE_URL)).andExpect(request -> {
            Map<?, ?> sent = JSON.readValue(((MockClientHttpRequest) request).getBodyAsString(), Map.class);
            assertEquals(expected.keySet(), sent.keySet());
            assertEquals(expected, sent, "same application should produce the example payload");
        }).andRespond(withSuccess("{\"modelVersion\":\"m\",\"approvalProbability\":0.5,\"threshold\":0.5}",
                MediaType.APPLICATION_JSON));

        model.score(APPLICATION);
        server.verify();
    }

    @Test
    void serverErrorFallsBackToEmpty() {
        server.expect(requestTo(SCORE_URL)).andRespond(withServerError());
        assertEquals(Optional.empty(), model.score(APPLICATION));
        assertEquals(1, fallbackCount());
    }

    @Test
    void circuitOpensAfterRepeatedFailuresAndStopsCallingTheService() {
        // Only two calls may reach the server; a third would fail the test inside MockRestServiceServer.
        server.expect(ExpectedCount.times(2), requestTo(SCORE_URL)).andRespond(withServerError());

        for (int i = 0; i < 4; i++) {
            assertEquals(Optional.empty(), model.score(APPLICATION));
        }
        server.verify();
        assertEquals(4, fallbackCount());
    }

    /** contracts/ lives at the repository root; walk up so this works from any module depth. */
    private static Path contractFile() {
        for (Path dir = Path.of("").toAbsolutePath(); dir != null; dir = dir.getParent()) {
            Path candidate = dir.resolve("contracts").resolve("score-request.example.json");
            if (Files.exists(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("contracts/score-request.example.json not found");
    }
}

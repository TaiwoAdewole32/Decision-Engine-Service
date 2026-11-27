package com.taiade.ruleengine.scoring;

import com.taiade.ruleengine.domain.model.CaseData;
import com.taiade.ruleengine.domain.scoring.ApprovalModel;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;

import java.util.Optional;

/**
 * Calls the FastAPI ML service. Fails safe: any error, timeout or open circuit returns empty, which
 * the rule set turns into a REVIEW decision. The circuit breaker stops a dead ML service from adding
 * its timeout to every request.
 */
public class HttpApprovalModel implements ApprovalModel {

    private static final Logger log = LoggerFactory.getLogger(HttpApprovalModel.class);

    record MlScoreResponse(String modelVersion, double approvalProbability, double threshold) {
    }

    private final RestClient client;
    private final CircuitBreaker breaker;
    private final Counter fallbacks;

    public HttpApprovalModel(RestClient client, CircuitBreaker breaker, MeterRegistry meters) {
        this.client = client;
        this.breaker = breaker;
        this.fallbacks = Counter.builder("fairloan.ml.fallback")
                .description("Decisions made without an ML score (routed to review)")
                .register(meters);
    }

    @Override
    public Optional<ModelScore> score(CaseData application) {
        try {
            MlScoreResponse body = breaker.executeSupplier(() -> client.post()
                    .uri("/v1/score")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(MlScoreRequest.from(application))
                    .retrieve()
                    .body(MlScoreResponse.class));
            if (body == null) {
                throw new IllegalStateException("empty response from ML service");
            }
            return Optional.of(new ModelScore(body.modelVersion(), body.approvalProbability()));
        } catch (CallNotPermittedException open) {
            fallbacks.increment();
            log.debug("ML circuit open; skipping model call");
            return Optional.empty();
        } catch (RuntimeException e) {
            fallbacks.increment();
            log.warn("ML scoring failed, routing to review: {}", e.toString());
            return Optional.empty();
        }
    }
}

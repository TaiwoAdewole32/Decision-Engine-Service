package com.taiade.ruleengine.config;

import com.taiade.ruleengine.domain.scoring.ApprovalModel;
import com.taiade.ruleengine.scoring.HttpApprovalModel;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Duration;

@Configuration
public class MlScoringConfig {

    private static final Logger log = LoggerFactory.getLogger(MlScoringConfig.class);

    @Bean
    public ApprovalModel approvalModel(
            @Value("${ml.service.enabled:true}") boolean enabled,
            @Value("${ml.service.url:http://localhost:8000}") String url,
            @Value("${ml.service.timeout-ms:300}") long timeoutMs,
            ObjectProvider<MeterRegistry> meters) {
        if (!enabled) {
            log.warn("ML service disabled (ml.service.enabled=false): every decision will be routed to REVIEW");
            return ApprovalModel.UNAVAILABLE;
        }
        log.info("ML scoring via {} (timeout {} ms)", url, timeoutMs);
        return httpApprovalModel(url, timeoutMs, meters.getIfAvailable(SimpleMeterRegistry::new));
    }

    /** Builds the real HTTP client. Public so it can be tested against a real local HTTP server. */
    public static HttpApprovalModel httpApprovalModel(String url, long timeoutMs, MeterRegistry meters) {
        Duration timeout = Duration.ofMillis(timeoutMs);
        // HTTP/1.1 explicitly: the JDK client defaults to HTTP/2 and sends an "Upgrade: h2c" header on plain
        // HTTP, which uvicorn does not support; the request body was lost and every call failed with 422.
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(timeout)
                .build());
        factory.setReadTimeout(timeout);
        RestClient client = RestClient.builder().baseUrl(url).requestFactory(factory).build();
        return new HttpApprovalModel(client, circuitBreaker(), meters);
    }

    /** Opens after half of the last 10 calls fail (min. 5 calls), then retries after 30 s. */
    static CircuitBreaker circuitBreaker() {
        return CircuitBreaker.of("ml-service", CircuitBreakerConfig.custom()
                .slidingWindowSize(10)
                .minimumNumberOfCalls(5)
                .failureRateThreshold(50)
                .waitDurationInOpenState(Duration.ofSeconds(30))
                .build());
    }
}

package com.taiade.ruleengine.api;

import com.taiade.ruleengine.domain.scoring.ApprovalModel;
import com.taiade.ruleengine.domain.scoring.ApprovalModel.ModelScore;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Boots the full app (H2 + Flyway) with a stub ML model and exercises the REST API end to end. */
@SpringBootTest
@AutoConfigureMockMvc
class DecisionApiIntegrationTest {

    private static final ModelScore STRONG = new ModelScore("test-model-v1", 0.97);
    /** What the stub model returns; tests switch it to empty to simulate an outage. */
    static final AtomicReference<Optional<ModelScore>> NEXT_SCORE = new AtomicReference<>(Optional.of(STRONG));

    @TestConfiguration
    static class StubModel {
        @Bean
        @Primary
        ApprovalModel stubApprovalModel() {
            return application -> NEXT_SCORE.get();
        }
    }

    private static final String GOOD_APPLICATION = """
            {
              "applicantId": "sarah251", "age": 35, "income": 96000, "creditScore": 750,
              "debtToIncome": 0.25, "hasLatePayments": false, "requestedAmount": 280000,
              "propertyValue": 350000, "loanTermMonths": 360,
              "loanPurpose": "HOME_PURCHASE", "loanType": "CONVENTIONAL", "employmentStatus": "EMPLOYED",
              "demographics": { "raceEthnicity": "BLACK_OR_AFRICAN_AMERICAN", "sex": "FEMALE" }
            }
            """;

    @Autowired
    private MockMvc mvc;

    @AfterEach
    void resetModel() {
        NEXT_SCORE.set(Optional.of(STRONG));
    }

    @Test
    void decideThenFetchDecision() throws Exception {
        MvcResult created = mvc.perform(post("/api/v1/decisions")
                        .contentType(MediaType.APPLICATION_JSON).content(GOOD_APPLICATION))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.decision").value("APPROVE"))
                .andExpect(jsonPath("$.score").value(130))
                .andExpect(jsonPath("$.ruleSetVersion").value("mortgage-v1"))
                .andExpect(jsonPath("$.modelVersion").value("test-model-v1"))
                .andExpect(jsonPath("$.modelApprovalProbability").value(0.97))
                .andExpect(jsonPath("$.demographics").doesNotExist())
                .andReturn();

        Matcher m = Pattern.compile("\"id\"\\s*:\\s*\"([0-9a-f-]{36})\"").matcher(created.getResponse().getContentAsString());
        assertTrue(m.find(), "response should contain an id");

        mvc.perform(get("/api/v1/decisions/" + m.group(1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.applicantId").value("sarah251"))
                .andExpect(jsonPath("$.modelVersion").value("test-model-v1"))
                .andExpect(jsonPath("$.trace.length()").value(19));
    }

    @Test
    void modelOutageRoutesToReviewInsteadOfFailing() throws Exception {
        NEXT_SCORE.set(Optional.empty());
        mvc.perform(post("/api/v1/decisions").contentType(MediaType.APPLICATION_JSON).content(GOOD_APPLICATION))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.decision").value("REVIEW"))
                .andExpect(jsonPath("$.modelVersion").doesNotExist())
                .andExpect(jsonPath("$.matchedRuleIds[0]").value("REVIEW_MODEL_UNAVAILABLE"));
    }

    @Test
    void invalidApplicationReturnsProblemDetail() throws Exception {
        mvc.perform(post("/api/v1/decisions").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"applicantId\":\"\",\"age\":15,\"creditScore\":900,\"loanTermMonths\":12}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Invalid loan application"))
                .andExpect(jsonPath("$.errors.age").exists())
                .andExpect(jsonPath("$.errors.creditScore").exists())
                .andExpect(jsonPath("$.errors.loanTermMonths").exists())
                .andExpect(jsonPath("$.errors.propertyValue").exists());
    }

    @Test
    void unknownDecisionIs404() throws Exception {
        mvc.perform(get("/api/v1/decisions/00000000-0000-0000-0000-000000000000"))
                .andExpect(status().isNotFound());
    }

    @Test
    void rulesAndFairnessEndpoints() throws Exception {
        mvc.perform(get("/api/v1/rules"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value("mortgage-v1"))
                .andExpect(jsonPath("$.fairnessWarnings.length()").value(0));

        mvc.perform(get("/api/v1/fairness/report").param("attribute", "SEX"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.attribute").value("SEX"));
    }
}

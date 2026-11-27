package com.taiade.ruleengine.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Boots the full app (H2 + Flyway) and exercises the REST API end to end. */
@SpringBootTest
@AutoConfigureMockMvc
class DecisionApiIntegrationTest {

    private static final String GOOD_APPLICATION = """
            {
              "applicantId": "sarah251", "age": 35, "income": 81000, "creditScore": 750,
              "debtToIncome": 0.25, "hasLatePayments": false, "requestedAmount": 20000,
              "loanPurpose": "AUTO", "employmentStatus": "EMPLOYED",
              "demographics": { "raceEthnicity": "BLACK_OR_AFRICAN_AMERICAN", "sex": "FEMALE" }
            }
            """;

    @Autowired
    private MockMvc mvc;

    @Test
    void decideThenFetchDecision() throws Exception {
        MvcResult created = mvc.perform(post("/api/v1/decisions")
                        .contentType(MediaType.APPLICATION_JSON).content(GOOD_APPLICATION))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.decision").value("APPROVE"))
                .andExpect(jsonPath("$.score").value(120))
                .andExpect(jsonPath("$.ruleSetVersion").value("lending-v1"))
                .andExpect(jsonPath("$.demographics").doesNotExist())
                .andReturn();

        Matcher m = Pattern.compile("\"id\"\\s*:\\s*\"([0-9a-f-]{36})\"").matcher(created.getResponse().getContentAsString());
        assertTrue(m.find(), "response should contain an id");

        mvc.perform(get("/api/v1/decisions/" + m.group(1)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.applicantId").value("sarah251"))
                .andExpect(jsonPath("$.trace.length()").value(13));
    }

    @Test
    void invalidApplicationReturnsProblemDetail() throws Exception {
        mvc.perform(post("/api/v1/decisions").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"applicantId\":\"\",\"age\":15,\"creditScore\":900}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Invalid loan application"))
                .andExpect(jsonPath("$.errors.age").exists())
                .andExpect(jsonPath("$.errors.creditScore").exists());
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
                .andExpect(jsonPath("$.version").value("lending-v1"))
                .andExpect(jsonPath("$.fairnessWarnings.length()").value(0));

        mvc.perform(get("/api/v1/fairness/report").param("attribute", "SEX"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.attribute").value("SEX"));
    }
}

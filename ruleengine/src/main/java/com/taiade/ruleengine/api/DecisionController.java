package com.taiade.ruleengine.api;

import com.taiade.ruleengine.service.DecisionService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/decisions")
public class DecisionController {

    private final DecisionService decisionService;

    public DecisionController(DecisionService decisionService) {
        this.decisionService = decisionService;
    }

    /** Evaluate a loan application and persist the decision with its full trace. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DecisionResponse decide(@Valid @RequestBody LoanApplicationRequest request) {
        return decisionService.decide(request);
    }

    /** Fetch a past decision, including the rule-by-rule explanation. */
    @GetMapping("/{id}")
    public DecisionResponse get(@PathVariable UUID id) {
        return decisionService.get(id);
    }
}

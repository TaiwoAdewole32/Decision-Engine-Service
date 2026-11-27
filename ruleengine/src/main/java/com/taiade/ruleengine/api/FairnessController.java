package com.taiade.ruleengine.api;

import com.taiade.ruleengine.fairness.FairnessReport;
import com.taiade.ruleengine.service.FairnessService;
import com.taiade.ruleengine.service.FairnessService.AuditAttribute;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/fairness")
public class FairnessController {

    private final FairnessService fairnessService;

    public FairnessController(FairnessService fairnessService) {
        this.fairnessService = fairnessService;
    }

    /**
     * Disparate-impact report over every stored decision.
     * Example: GET /api/v1/fairness/report?attribute=RACE_ETHNICITY
     */
    @GetMapping("/report")
    public FairnessReport report(@RequestParam(defaultValue = "RACE_ETHNICITY") AuditAttribute attribute) {
        return fairnessService.report(attribute);
    }
}

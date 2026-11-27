package com.taiade.ruleengine.api;

import com.taiade.ruleengine.domain.rule.RuleEngine;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/rules")
public class RuleController {

    private final RuleEngine engine;

    public RuleController(RuleEngine engine) {
        this.engine = engine;
    }

    @GetMapping
    public RuleSetView rules() {
        return RuleSetView.of(engine);
    }
}

package com.taiade.ruleengine.config;

import com.taiade.ruleengine.domain.rule.DefaultLendingRules;
import com.taiade.ruleengine.domain.rule.RuleEngine;
import com.taiade.ruleengine.fairness.FairnessAuditor;
import com.taiade.ruleengine.fairness.RuleSetLinter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class EngineConfig {

    private static final Logger log = LoggerFactory.getLogger(EngineConfig.class);

    @Bean
    public RuleEngine ruleEngine() {
        RuleEngine engine = DefaultLendingRules.engine();
        RuleSetLinter.lint(engine.getRules()).forEach(log::warn);
        log.info("Loaded rule set {} with {} rules", engine.getVersion(), engine.getRules().size());
        return engine;
    }

    @Bean
    public FairnessAuditor fairnessAuditor(@Value("${fairness.min-group-size:30}") int minGroupSize) {
        return new FairnessAuditor(minGroupSize);
    }
}

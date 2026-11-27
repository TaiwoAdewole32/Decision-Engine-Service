package com.taiade.ruleengine.service;

import com.taiade.ruleengine.api.DecisionResponse;
import com.taiade.ruleengine.api.LoanApplicationRequest;
import com.taiade.ruleengine.domain.decision.Decision;
import com.taiade.ruleengine.domain.model.ApplicantDemographics;
import com.taiade.ruleengine.domain.model.CaseData;
import com.taiade.ruleengine.domain.model.DecisionResult;
import com.taiade.ruleengine.domain.rule.RuleEngine;
import com.taiade.ruleengine.domain.scoring.ApprovalModel;
import com.taiade.ruleengine.domain.scoring.ApprovalModel.ModelScore;
import com.taiade.ruleengine.persistence.DecisionRecord;
import com.taiade.ruleengine.persistence.DecisionRecordRepository;
import com.taiade.ruleengine.persistence.TraceEntryEmbeddable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class DecisionService {

    private final RuleEngine engine;
    private final ApprovalModel model;
    private final DecisionRecordRepository repository;
    private final Clock clock;

    // Two constructors exist (the other injects a Clock for tests), so Spring needs to be told which one to use.
    @Autowired
    public DecisionService(RuleEngine engine, ApprovalModel model, DecisionRecordRepository repository) {
        this(engine, model, repository, Clock.systemUTC());
    }

    DecisionService(RuleEngine engine, ApprovalModel model, DecisionRecordRepository repository, Clock clock) {
        this.engine = engine;
        this.model = model;
        this.repository = repository;
        this.clock = clock;
    }

    @Transactional
    public DecisionResponse decide(LoanApplicationRequest request) {
        // The engine and the model only ever receive CaseData; demographics are split off here.
        CaseData application = request.toCaseData();
        Optional<ModelScore> modelScore = model.score(application);
        DecisionResult result = engine.evaluate(application.withModelApprovalProbability(
                modelScore.map(ModelScore::approvalProbability).orElse(null)));
        ApplicantDemographics demographics = request.demographicsOrDefault();

        DecisionRecord record = new DecisionRecord(
                UUID.randomUUID(),
                Instant.now(clock),
                engine.getVersion(),
                request.applicantId(),
                request.age(),
                request.income(),
                request.creditScore(),
                request.debtToIncome(),
                request.hasLatePayments(),
                request.requestedAmount(),
                request.loanPurpose().name(),
                request.employmentStatus().name(),
                result.decision().name(),
                result.score(),
                result.reasons(),
                result.matchedRuleIds(),
                result.trace().stream().map(TraceEntryEmbeddable::new).toList(),
                demographics.raceEthnicity().name(),
                demographics.sex().name())
                .withMortgageDetails(
                        request.propertyValue(),
                        request.loanType().name(),
                        request.loanTermMonths(),
                        modelScore.map(ModelScore::modelVersion).orElse(null),
                        modelScore.map(ModelScore::approvalProbability).orElse(null));

        return toResponse(repository.save(record));
    }

    @Transactional(readOnly = true)
    public DecisionResponse get(UUID id) {
        return repository.findById(id)
                .map(DecisionService::toResponse)
                .orElseThrow(() -> new DecisionNotFoundException(id));
    }

    private static DecisionResponse toResponse(DecisionRecord r) {
        return new DecisionResponse(
                r.getId(),
                r.getApplicantId(),
                Decision.valueOf(r.getOutcome()),
                r.getScore(),
                List.copyOf(r.getReasons()),
                List.copyOf(r.getMatchedRuleIds()),
                r.getTrace().stream().map(TraceEntryEmbeddable::toTraceEntry).toList(),
                r.getRuleSetVersion(),
                r.getModelVersion(),
                r.getModelApprovalProbability(),
                r.getDecidedAt());
    }
}

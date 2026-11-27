package com.taiade.ruleengine.service;

import com.taiade.ruleengine.domain.decision.Decision;
import com.taiade.ruleengine.fairness.FairnessAuditor;
import com.taiade.ruleengine.fairness.FairnessReport;
import com.taiade.ruleengine.persistence.DecisionRecordRepository;
import com.taiade.ruleengine.persistence.DecisionRecordRepository.AuditRow;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.function.Function;

@Service
public class FairnessService {

    public enum AuditAttribute {
        RACE_ETHNICITY(AuditRow::getRaceEthnicity),
        SEX(AuditRow::getSex);

        private final Function<AuditRow, String> extractor;

        AuditAttribute(Function<AuditRow, String> extractor) {
            this.extractor = extractor;
        }
    }

    private final DecisionRecordRepository repository;
    private final FairnessAuditor auditor;

    public FairnessService(DecisionRecordRepository repository, FairnessAuditor auditor) {
        this.repository = repository;
        this.auditor = auditor;
    }

    @Transactional(readOnly = true)
    public FairnessReport report(AuditAttribute attribute) {
        List<FairnessAuditor.Observation> observations = repository.findAuditRows().stream()
                .map(row -> new FairnessAuditor.Observation(
                        attribute.extractor.apply(row), Decision.valueOf(row.getOutcome())))
                .toList();
        return auditor.audit(attribute.name(), observations);
    }
}

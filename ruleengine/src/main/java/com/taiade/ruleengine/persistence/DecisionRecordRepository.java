package com.taiade.ruleengine.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

public interface DecisionRecordRepository extends JpaRepository<DecisionRecord, UUID> {

    /** Lightweight projection for the fairness audit: avoids loading reasons/trace collections. */
    interface AuditRow {
        String getRaceEthnicity();
        String getSex();
        String getOutcome();
    }

    @Query("select d.raceEthnicity as raceEthnicity, d.sex as sex, d.outcome as outcome from DecisionRecord d")
    List<AuditRow> findAuditRows();
}

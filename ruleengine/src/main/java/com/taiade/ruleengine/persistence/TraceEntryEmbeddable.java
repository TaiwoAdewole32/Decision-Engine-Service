package com.taiade.ruleengine.persistence;

import com.taiade.ruleengine.domain.model.TraceEntry;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

@Embeddable
public class TraceEntryEmbeddable {

    @Column(name = "rule_id", nullable = false, length = 100)
    private String ruleId;

    @Column(name = "matched", nullable = false)
    private boolean matched;

    @Column(name = "details", nullable = false, length = 2000)
    private String details;

    protected TraceEntryEmbeddable() {
    }

    public TraceEntryEmbeddable(TraceEntry entry) {
        this.ruleId = entry.ruleId();
        this.matched = entry.matched();
        String d = entry.details();
        this.details = d.length() > 2000 ? d.substring(0, 1997) + "..." : d;
    }

    public TraceEntry toTraceEntry() {
        return new TraceEntry(ruleId, matched, details);
    }
}

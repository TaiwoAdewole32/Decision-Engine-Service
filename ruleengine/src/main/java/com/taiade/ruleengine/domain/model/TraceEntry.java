package com.taiade.ruleengine.domain.model;

/**
 * One line of the audit trail: which rule was evaluated, whether it matched, and the
 * human-readable explanation of the check (including the actual value that was compared).
 */
public record TraceEntry(String ruleId, boolean matched, String details) {
}

package com.taiade.ruleengine.domain.condition;

public enum Operator {
    EQUALS,
    NOT_EQUALS,
    GREATER_THAN,
    LESS_THAN,
    GREATER_THAN_OR_EQUALS,
    LESS_THAN_OR_EQUALS,
    CONTAINS,
    NOT_CONTAINS,
    /** True when the field has no value. The only operator that matches a null; its expected value is ignored. */
    IS_MISSING
}

package com.taiade.ruleengine.service;

import java.util.UUID;

public class DecisionNotFoundException extends RuntimeException {
    public DecisionNotFoundException(UUID id) {
        super("No decision with id " + id);
    }
}

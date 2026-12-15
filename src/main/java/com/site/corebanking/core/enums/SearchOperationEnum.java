package com.site.corebanking.core.enums;

public enum SearchOperationEnum {
    EQUAL, NOT_EQUAL,
    GREATER_THAN, GREATER_THAN_OR_EQUAL,
    LESS_THAN, LESS_THAN_OR_EQUAL,
    LIKE, NOT_LIKE,
    IN, NOT_IN,
    IS_NULL(false), IS_NOT_NULL(false);

    private final boolean requiresValue;

    SearchOperationEnum() {
        this(true);
    }

    SearchOperationEnum(boolean requiresValue) {
        this.requiresValue = requiresValue;
    }

    public boolean requiresValue() {
        return requiresValue;
    }
}

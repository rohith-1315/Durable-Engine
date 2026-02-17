package com.durableengine;

/**
 * Represents the execution status of a step in a durable workflow.
 */
public enum StepStatus {
    PENDING("pending"),
    RUNNING("running"),
    COMPLETED("completed"),
    FAILED("failed");

    private final String value;

    StepStatus(String value) {
        this.value = value;
    }

    public String getValue() {
        return value;
    }

    public static StepStatus fromString(String value) {
        for (StepStatus status : StepStatus.values()) {
            if (status.value.equals(value)) {
                return status;
            }
        }
        throw new IllegalArgumentException("Unknown status: " + value);
    }
}

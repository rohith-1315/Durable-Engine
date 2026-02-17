package com.durableengine;

/**
 * Generic result of a step execution, containing the actual result and metadata.
 */
public class StepResult<T> {
    private final T value;
    private final StepStatus status;
    private final String stepKey;
    private final long sequenceId;
    private final long timestamp;

    public StepResult(T value, StepStatus status, String stepKey, long sequenceId) {
        this.value = value;
        this.status = status;
        this.stepKey = stepKey;
        this.sequenceId = sequenceId;
        this.timestamp = System.currentTimeMillis();
    }

    public T getValue() {
        return value;
    }

    public StepStatus getStatus() {
        return status;
    }

    public String getStepKey() {
        return stepKey;
    }

    public long getSequenceId() {
        return sequenceId;
    }

    public long getTimestamp() {
        return timestamp;
    }

    public boolean isCompleted() {
        return status == StepStatus.COMPLETED;
    }

    @Override
    public String toString() {
        return "StepResult{" +
                "stepKey='" + stepKey + '\'' +
                ", status=" + status +
                ", sequenceId=" + sequenceId +
                ", timestamp=" + timestamp +
                '}';
    }
}

package com.durableengine.context;

import com.durableengine.StepStatus;

/**
 * Interface for the persistence layer that stores step execution results.
 */
public interface DurablePersistence {

    /**
     * Save the result of a step execution
     */
    void saveStepResult(String workflowId, String stepKey, long sequenceId, String serializedResult, StepStatus status) throws Exception;

    /**
     * Retrieve a previously executed step result
     */
    String getStepResult(String workflowId, String stepKey) throws Exception;

    /**
     * Check if a step has been executed
     */
    boolean hasStepExecuted(String workflowId, String stepKey) throws Exception;

    /**
     * Get the status of a step
     */
    StepStatus getStepStatus(String workflowId, String stepKey) throws Exception;

    /**
     * Mark a step as running (for zombie detection)
     */
    void markStepAsRunning(String workflowId, String stepKey, long sequenceId) throws Exception;

    /**
     * Initialize the persistence layer (create tables if needed)
     */
    void initialize() throws Exception;

    /**
     * Clear all workflow data (useful for testing)
     */
    void clearWorkflow(String workflowId) throws Exception;

    /**
     * Get the highest sequence ID for a workflow (for resuming)
     */
    long getHighestSequenceId(String workflowId) throws Exception;
}

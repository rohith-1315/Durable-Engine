package com.durableengine.context;

import java.util.concurrent.Callable;

/**
 * The main interface for interacting with the durable execution engine.
 * Workflows use this context to execute steps that are automatically memoized
 * and can be resumed after failures.
 */
public interface WorkflowContext {

    /**
     * Execute a step with automatic memoization and crash-resilience.
     * 
     * @param stepId The unique identifier for this step within the workflow
     * @param fn The function to execute (callable)
     * @param <T> The return type of the function
     * @return The result of the function (cached if previously executed)
     * @throws Exception if the step execution fails
     */
    <T> T step(String stepId, Callable<T> fn) throws Exception;

    /**
     * Get the workflow ID (unique identifier for this workflow instance)
     */
    String getWorkflowId();

    /**
     * Get the current sequence ID (logical clock)
     */
    long getCurrentSequenceId();

    /**
     * Increment and get the next sequence ID
     */
    long getNextSequenceId();

    /**
     * Check if a step has been completed previously
     */
    boolean isStepCompleted(String stepId);

    /**
     * Access the underlying persistence mechanism for advanced use cases
     */
    DurablePersistence getPersistence();
}

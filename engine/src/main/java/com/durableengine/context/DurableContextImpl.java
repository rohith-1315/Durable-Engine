package com.durableengine.context;

import com.durableengine.StepStatus;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Implementation of WorkflowContext that provides durable step execution.
 * Each step is automatically memoized and can be resumed after failures.
 */
public class DurableContextImpl implements WorkflowContext {
    private static final Logger logger = LoggerFactory.getLogger(DurableContextImpl.class);

    private final String workflowId;
    private final DurablePersistence persistence;
    private final AtomicLong sequenceCounter;

    public DurableContextImpl(String workflowId, DurablePersistence persistence) throws Exception {
        this.workflowId = workflowId;
        this.persistence = persistence;
        this.sequenceCounter = new AtomicLong(0);

        // Initialize persistence
        persistence.initialize();

        // Keep sequence counter at 0 - it will naturally increment as steps are encountered
        // This allows cache lookups to find steps from any previous execution
        logger.info("Initialized context for workflow: {}", workflowId);
    }

    @Override
    public <T> T step(String stepId, Callable<T> fn) throws Exception {
        long sequenceId = getNextSequenceId();
        String stepKey = buildStepKey(stepId, sequenceId);

        logger.info("Executing step: stepId={}, sequenceId={}, stepKey={}", stepId, sequenceId, stepKey);

        // Check if this step has already been executed
        if (persistence.hasStepExecuted(workflowId, stepKey)) {
            logger.info("Step already completed, retrieving cached result: {}", stepKey);
            return deserializeResult(persistence.getStepResult(workflowId, stepKey));
        }

        // Mark the step as running (for zombie detection)
        persistence.markStepAsRunning(workflowId, stepKey, sequenceId);

        try {
            // Execute the actual function
            logger.debug("Running step function: {}", stepKey);
            T result = fn.call();

            // Serialize and save the result
            String serializedResult = serializeResult(result);
            persistence.saveStepResult(workflowId, stepKey, sequenceId, serializedResult, StepStatus.COMPLETED);

            logger.info("Step completed successfully: {}", stepKey);
            return result;

        } catch (Exception e) {
            // Mark the step as failed
            logger.error("Step failed: {}", stepKey, e);
            persistence.saveStepResult(workflowId, stepKey, sequenceId, null, StepStatus.FAILED);
            throw e;
        }
    }

    @Override
    public String getWorkflowId() {
        return workflowId;
    }

    @Override
    public long getCurrentSequenceId() {
        return sequenceCounter.get();
    }

    @Override
    public long getNextSequenceId() {
        return sequenceCounter.incrementAndGet();
    }

    @Override
    public boolean isStepCompleted(String stepId) {
        long currentSeq = getCurrentSequenceId();
        String stepKey = buildStepKey(stepId, currentSeq);
        try {
            return persistence.hasStepExecuted(workflowId, stepKey);
        } catch (Exception e) {
            logger.error("Error checking step completion", e);
            return false;
        }
    }

    @Override
    public DurablePersistence getPersistence() {
        return persistence;
    }

    private String buildStepKey(String stepId, long sequenceId) {
        return stepId + "::" + sequenceId;
    }

    private String serializeResult(Object result) throws Exception {
        if (result == null) {
            return null;
        }

        JSONObject json = new JSONObject();
        json.put("type", result.getClass().getName());
        json.put("value", result.toString());

        // Handle common types
        if (result instanceof String) {
            json.put("value", result);
        } else if (result instanceof Number) {
            json.put("value", result);
        } else if (result instanceof Boolean) {
            json.put("value", result);
        } else {
            // For custom objects, use toString (can be enhanced with proper serialization)
            json.put("value", result.toString());
        }

        return json.toString();
    }

    @SuppressWarnings("unchecked")
    private <T> T deserializeResult(String serialized) throws Exception {
        if (serialized == null) {
            return null;
        }

        JSONObject json = new JSONObject(serialized);
        Object value = json.get("value");

        // Return as generic type (caller is responsible for casting)
        return (T) value;
    }
}

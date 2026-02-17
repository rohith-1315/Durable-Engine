package com.durableengine;

import com.durableengine.context.DurableContextImpl;
import com.durableengine.context.WorkflowContext;
import com.durableengine.db.SQLiteWorkflowStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.Callable;

/**
 * Main entry point for the Durable Execution Engine.
 * Provides methods to start or resume durable workflows with automatic memoization.
 *
 * Example usage:
 * <pre>
 *     DurableEngine engine = new DurableEngine("./workflows.db");
 *     engine.run("my-workflow", ctx -> {
 *         String user = ctx.step("create-user", () -> createUser("John"));
 *         ctx.step("send-email", () -> sendEmail(user));
 *         return user;
 *     });
 * </pre>
 */
public class DurableEngine {
    private static final Logger logger = LoggerFactory.getLogger(DurableEngine.class);

    private final SQLiteWorkflowStore store;

    /**
     * Create a new DurableEngine with the specified database path.
     *
     * @param dbPath The path to the SQLite database file
     */
    public DurableEngine(String dbPath) {
        this.store = new SQLiteWorkflowStore(dbPath);
        try {
            store.initialize();
        } catch (Exception e) {
            logger.error("Failed to initialize database", e);
            throw new RuntimeException("Failed to initialize DurableEngine", e);
        }
    }

    /**
     * Run or resume a durable workflow.
     * 
     * @param workflowId The unique identifier for this workflow instance
     * @param workflow The workflow function that uses the context to execute steps
     * @param <T> The return type of the workflow
     * @return The result of the workflow execution
     * @throws Exception if the workflow fails
     */
    public <T> T run(String workflowId, Callable<T> workflow) throws Exception {
        return run(workflowId, ctx -> workflow.call());
    }

    /**
     * Run or resume a durable workflow with access to the context.
     *
     * @param workflowId The unique identifier for this workflow instance
     * @param workflow The workflow function that receives the context
     * @param <T> The return type of the workflow
     * @return The result of the workflow execution
     * @throws Exception if the workflow fails
     */
    public <T> T run(String workflowId, WorkflowCallable<T> workflow) throws Exception {
        logger.info("Starting or resuming workflow: {}", workflowId);

        try {
            WorkflowContext context = new DurableContextImpl(workflowId, store);
            T result = workflow.call(context);
            logger.info("Workflow completed successfully: {}", workflowId);
            return result;
        } catch (Exception e) {
            logger.error("Workflow failed: {}", workflowId, e);
            throw e;
        }
    }

    /**
     * Clear all state for a workflow (useful for testing or restarting from scratch).
     *
     * @param workflowId The workflow ID to clear
     * @throws Exception if clearing fails
     */
    public void clearWorkflow(String workflowId) throws Exception {
        logger.info("Clearing workflow: {}", workflowId);
        store.clearWorkflow(workflowId);
    }

    /**
     * Functional interface for workflows that use the context.
     */
    @FunctionalInterface
    public interface WorkflowCallable<T> {
        T call(WorkflowContext context) throws Exception;
    }
}

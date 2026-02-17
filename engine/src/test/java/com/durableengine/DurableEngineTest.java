package com.durableengine;

import com.durableengine.context.DurableContextImpl;
import com.durableengine.db.SQLiteWorkflowStore;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for the Durable Execution Engine.
 * Tests memoization, resumption, and concurrency handling.
 */
@DisplayName("Durable Engine Tests")
public class DurableEngineTest {

    private static final String TEST_DB = "./test-workflows.db";
    private DurableEngine engine;

    @BeforeEach
    void setUp() throws Exception {
        // Clean up previous test database
        File dbFile = new File(TEST_DB);
        if (dbFile.exists()) {
            Files.delete(Paths.get(TEST_DB));
        }

        engine = new DurableEngine(TEST_DB);
    }

    @AfterEach
    void tearDown() throws Exception {
        // Clean up test database
        File dbFile = new File(TEST_DB);
        if (dbFile.exists()) {
            Files.delete(Paths.get(TEST_DB));
        }
    }

    @Test
    @DisplayName("Step execution returns correct result")
    void testStepExecution() throws Exception {
        String result = engine.run("test-workflow-1", ctx ->
                ctx.step("step-1", () -> "Hello World")
        );

        assertEquals("Hello World", result);
    }

    @Test
    @DisplayName("Completed steps are not re-executed (memoization)")
    void testMemoization() throws Exception {
        AtomicInteger callCount = new AtomicInteger(0);

        // First execution
        engine.run("test-workflow-2", ctx -> {
            ctx.step("step-1", () -> {
                callCount.incrementAndGet();
                return "result";
            });
            return null;
        });

        assertEquals(1, callCount.get(), "Step should be executed once");

        // Resume execution - step should not be executed again
        engine.run("test-workflow-2", ctx -> {
            ctx.step("step-1", () -> {
                callCount.incrementAndGet();
                return "result";
            });
            return null;
        });

        assertEquals(1, callCount.get(), "Step should not be executed again (should be memoized)");
    }

    @Test
    @DisplayName("Multiple steps execute in sequence")
    void testMultipleSteps() throws Exception {
        StringBuilder sequence = new StringBuilder();

        engine.run("test-workflow-3", ctx -> {
            ctx.step("step-1", () -> {
                sequence.append("A");
                return null;
            });

            ctx.step("step-2", () -> {
                sequence.append("B");
                return null;
            });

            ctx.step("step-3", () -> {
                sequence.append("C");
                return null;
            });

            return null;
        });

        assertEquals("ABC", sequence.toString());
    }

    @Test
    @DisplayName("Workflow resumes from correct point after failure")
    void testResumesAfterFailure() throws Exception {
        AtomicInteger executionCount = new AtomicInteger(0);

        // First run: execute step 1, then fail on step 2
        assertThrows(Exception.class, () -> {
            engine.run("test-workflow-4", ctx -> {
                ctx.step("step-1", () -> {
                    executionCount.incrementAndGet();
                    return "step-1-result";
                });

                ctx.step("step-2", () -> {
                    executionCount.incrementAndGet();
                    throw new Exception("Step 2 failed");
                });

                return null;
            });
        });

        assertEquals(2, executionCount.get(), "Steps 1 and 2 should have been executed");

        // Resume: step 1 should be skipped, step 2 should be retried
        assertThrows(Exception.class, () -> {
            engine.run("test-workflow-4", ctx -> {
                ctx.step("step-1", () -> {
                    executionCount.incrementAndGet();
                    return "step-1-result";
                });

                ctx.step("step-2", () -> {
                    executionCount.incrementAndGet();
                    throw new Exception("Step 2 failed again");
                });

                return null;
            });
        });

        assertEquals(3, executionCount.get(), "Step 1 should be skipped, step 2 re-executed");
    }

    @Test
    @DisplayName("Different workflows don't interfere with each other")
    void testWorkflowIsolation() throws Exception {
        String result1 = engine.run("workflow-A", ctx ->
                ctx.step("step-1", () -> "result-A")
        );

        String result2 = engine.run("workflow-B", ctx ->
                ctx.step("step-1", () -> "result-B")
        );

        assertEquals("result-A", result1);
        assertEquals("result-B", result2);

        // Verify isolation by resuming
        result1 = engine.run("workflow-A", ctx ->
                ctx.step("step-1", () -> "should-not-execute")
        );

        assertEquals("result-A", result1, "Should use cached result from workflow A");
    }

    @Test
    @DisplayName("Sequence IDs prevent name collisions in loops")
    void testSequenceTracking() throws Exception {
        // Simulate a loop that executes the same named step multiple times
        AtomicInteger callCount = new AtomicInteger(0);

        engine.run("test-workflow-5", ctx -> {
            for (int i = 0; i < 3; i++) {
                final int index = i;
                ctx.step("loop-step", () -> {
                    callCount.incrementAndGet();
                    return index;
                });
            }
            return null;
        });

        assertEquals(3, callCount.get(), "Loop step should execute 3 times");

        // Resume execution - all steps should be cached
        engine.run("test-workflow-5", ctx -> {
            for (int i = 0; i < 3; i++) {
                final int index = i;
                ctx.step("loop-step", () -> {
                    callCount.incrementAndGet();
                    return index;
                });
            }
            return null;
        });

        assertEquals(3, callCount.get(), "Loop steps should be cached, not re-executed");
    }

    @Test
    @DisplayName("Supports different return types")
    void testGenericTypes() throws Exception {
        // String
        String str = engine.run("test-generic-1", ctx ->
                ctx.step("string-step", () -> "hello")
        );
        assertEquals("hello", str);

        // Integer
        Integer num = engine.run("test-generic-2", ctx ->
                ctx.step("int-step", () -> 42)
        );
        assertEquals(42, num.intValue());

        // Boolean
        Boolean bool = engine.run("test-generic-3", ctx ->
                ctx.step("bool-step", () -> true)
        );
        assertTrue(bool);
    }

    @Test
    @DisplayName("Step status tracking works correctly")
    void testStepStatusTracking() throws Exception {
        engine.run("test-workflow-status", ctx -> {
            ctx.step("step-1", () -> {
                assertFalse(ctx.isStepCompleted("step-1"), "Step should not be marked as completed during execution");
                return "result";
            });

            assertTrue(ctx.isStepCompleted("step-1"), "Step should be marked as completed after execution");

            return null;
        });
    }

    @Test
    @DisplayName("Workflow can be cleared and restarted")
    void testWorkflowClearance() throws Exception {
        AtomicInteger callCount = new AtomicInteger(0);

        // First run
        engine.run("test-workflow-clear", ctx ->
                ctx.step("step-1", () -> {
                    callCount.incrementAndGet();
                    return "result";
                })
        );

        assertEquals(1, callCount.get());

        // Clear workflow
        engine.clearWorkflow("test-workflow-clear");

        // Second run - step should execute again
        engine.run("test-workflow-clear", ctx ->
                ctx.step("step-1", () -> {
                    callCount.incrementAndGet();
                    return "result";
                })
        );

        assertEquals(2, callCount.get(), "Step should execute again after clearing workflow");
    }

    @Test
    @DisplayName("Handles null results correctly")
    void testNullResults() throws Exception {
        String result = engine.run("test-workflow-null", ctx ->
                ctx.step("null-step", () -> null)
        );

        assertNull(result);

        // Resume should return null again
        String result2 = engine.run("test-workflow-null", ctx ->
                ctx.step("null-step", () -> {
                    fail("Should not execute again");
                    return "unreachable";
                })
        );

        assertNull(result2);
    }
}

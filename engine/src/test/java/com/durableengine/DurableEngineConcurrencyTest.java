package com.durableengine;

import com.durableengine.db.SQLiteWorkflowStore;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Concurrency stress tests for the Durable Execution Engine.
 * Verifies thread safety and proper handling of concurrent step execution.
 */
@DisplayName("Durable Engine - Concurrency Tests")
public class DurableEngineConcurrencyTest {

    private static final String TEST_DB = "./test-concurrent-workflows.db";
    private DurableEngine engine;

    @BeforeEach
    void setUp() throws Exception {
        File dbFile = new File(TEST_DB);
        if (dbFile.exists()) {
            Files.delete(Paths.get(TEST_DB));
        }
        engine = new DurableEngine(TEST_DB);
    }

    @AfterEach
    void tearDown() throws Exception {
        File dbFile = new File(TEST_DB);
        if (dbFile.exists()) {
            Files.delete(Paths.get(TEST_DB));
        }
    }

    @Test
    @DisplayName("Multiple concurrent steps execute and memoize correctly")
    void testConcurrentStepExecution() throws Exception {
        AtomicInteger execCount = new AtomicInteger(0);

        engine.run("concurrent-test", ctx -> {
            CompletableFuture<String> step1 = CompletableFuture.supplyAsync(() -> {
                try {
                    return ctx.step("step-1", () -> {
                        execCount.incrementAndGet();
                        Thread.sleep(100);
                        return "result-1";
                    });
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            });

            CompletableFuture<String> step2 = CompletableFuture.supplyAsync(() -> {
                try {
                    return ctx.step("step-2", () -> {
                        execCount.incrementAndGet();
                        Thread.sleep(100);
                        return "result-2";
                    });
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            });

            String r1 = step1.join();
            String r2 = step2.join();

            assertEquals("result-1", r1);
            assertEquals("result-2", r2);
            return null;
        });

        assertEquals(2, execCount.get(), "Both steps should execute once");

        // Resume: both should be cached
        engine.run("concurrent-test", ctx -> {
            CompletableFuture<String> step1 = CompletableFuture.supplyAsync(() -> {
                try {
                    return ctx.step("step-1", () -> {
                        execCount.incrementAndGet();
                        return "should-not-execute";
                    });
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            });

            CompletableFuture<String> step2 = CompletableFuture.supplyAsync(() -> {
                try {
                    return ctx.step("step-2", () -> {
                        execCount.incrementAndGet();
                        return "should-not-execute";
                    });
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            });

            String r1 = step1.join();
            String r2 = step2.join();

            assertEquals("result-1", r1);
            assertEquals("result-2", r2);
            return null;
        });

        assertEquals(2, execCount.get(), "Concurrent steps should be cached on resume");
    }

    @Test
    @DisplayName("High concurrency doesn't cause SQLITE_BUSY errors")
    void testHighConcurrencyNoErrors() throws Exception {
        List<CompletableFuture<String>> futures = new ArrayList<>();

        for (int i = 0; i < 5; i++) {
            final int threadNum = i;
            CompletableFuture<String> future = CompletableFuture.supplyAsync(() -> {
                try {
                    return engine.run("high-concurrency-" + threadNum, ctx -> {
                        return ctx.step("step-" + threadNum, () -> {
                            Thread.sleep(50);
                            return "result-" + threadNum;
                        });
                    });
                } catch (Exception e) {
                    fail("Should not get exception: " + e.getMessage());
                    return null;
                }
            });
            futures.add(future);
        }

        // All futures should complete successfully
        CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();

        for (int i = 0; i < 5; i++) {
            assertEquals("result-" + i, futures.get(i).join());
        }
    }

    @Test
    @DisplayName("Concurrent steps in same workflow maintain isolation")
    void testConcurrentStepsWithinSameWorkflow() throws Exception {
        AtomicInteger step1Exec = new AtomicInteger(0);
        AtomicInteger step2Exec = new AtomicInteger(0);

        engine.run("same-workflow-concurrent", ctx -> {
            CompletableFuture<String> f1 = CompletableFuture.supplyAsync(() -> {
                try {
                    return ctx.step("concurrent-step-1", () -> {
                        step1Exec.incrementAndGet();
                        Thread.sleep(200);
                        return "result-1";
                    });
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            });

            CompletableFuture<String> f2 = CompletableFuture.supplyAsync(() -> {
                try {
                    return ctx.step("concurrent-step-2", () -> {
                        step2Exec.incrementAndGet();
                        Thread.sleep(200);
                        return "result-2";
                    });
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            });

            f1.join();
            f2.join();

            return null;
        });

        assertEquals(1, step1Exec.get());
        assertEquals(1, step2Exec.get());

        // Sequential steps after concurrent steps
        engine.run("same-workflow-concurrent", ctx -> {
            String r1 = ctx.step("concurrent-step-1", () -> {
                step1Exec.incrementAndGet();
                return "new-1";
            });

            String r2 = ctx.step("concurrent-step-2", () -> {
                step2Exec.incrementAndGet();
                return "new-2";
            });

            assertEquals("result-1", r1, "Should be cached");
            assertEquals("result-2", r2, "Should be cached");

            return null;
        });

        assertEquals(1, step1Exec.get(), "Step 1 should not execute again");
        assertEquals(1, step2Exec.get(), "Step 2 should not execute again");
    }

    @Test
    @DisplayName("Sequence tracking works correctly under concurrency")
    void testSequenceTrackingUnderConcurrency() throws Exception {
        AtomicInteger execCount = new AtomicInteger(0);

        engine.run("sequence-concurrent", ctx -> {
            // Loop with concurrent execution
            for (int i = 0; i < 3; i++) {
                final int iteration = i;
                CompletableFuture<Integer> future = CompletableFuture.supplyAsync(() -> {
                    try {
                        return ctx.step("loop-step", () -> {
                            execCount.incrementAndGet();
                            Thread.sleep(50);
                            return iteration;
                        });
                    } catch (Exception e) {
                        throw new RuntimeException(e);
                    }
                });

                // Wait for each iteration to complete sequentially
                future.join();
            }

            return null;
        });

        assertEquals(3, execCount.get(), "All 3 iterations should execute");

        // Resume: all should be cached
        engine.run("sequence-concurrent", ctx -> {
            for (int i = 0; i < 3; i++) {
                final int iteration = i;
                CompletableFuture<Integer> future = CompletableFuture.supplyAsync(() -> {
                    try {
                        return ctx.step("loop-step", () -> {
                            execCount.incrementAndGet();
                            return iteration;
                        });
                    } catch (Exception e) {
                        throw new RuntimeException(e);
                    }
                });

                future.join();
            }

            return null;
        });

        assertEquals(3, execCount.get(), "Loop steps should be cached on resume");
    }

    @Test
    @DisplayName("Concurrent failure handling works correctly")
    void testConcurrentFailureHandling() throws Exception {
        AtomicInteger execCount = new AtomicInteger(0);

        // First run: execute steps 1 and 2, then fail on step 3
        assertThrows(Exception.class, () -> {
            engine.run("concurrent-failures", ctx -> {
                CompletableFuture<String> f1 = CompletableFuture.supplyAsync(() -> {
                    try {
                        return ctx.step("concurrent-1", () -> {
                            execCount.incrementAndGet();
                            Thread.sleep(50);
                            return "ok-1";
                        });
                    } catch (Exception e) {
                        throw new RuntimeException(e);
                    }
                });

                CompletableFuture<String> f2 = CompletableFuture.supplyAsync(() -> {
                    try {
                        return ctx.step("concurrent-2", () -> {
                            execCount.incrementAndGet();
                            Thread.sleep(50);
                            return "ok-2";
                        });
                    } catch (Exception e) {
                        throw new RuntimeException(e);
                    }
                });

                f1.join();
                f2.join();

                // This step fails
                ctx.step("concurrent-3", () -> {
                    execCount.incrementAndGet();
                    throw new Exception("Intentional failure");
                });

                return null;
            });
        });

        assertEquals(3, execCount.get());

        // Resume: steps 1 and 2 should be cached, step 3 should be attempted again
        assertThrows(Exception.class, () -> {
            engine.run("concurrent-failures", ctx -> {
                CompletableFuture<String> f1 = CompletableFuture.supplyAsync(() -> {
                    try {
                        return ctx.step("concurrent-1", () -> {
                            execCount.incrementAndGet();
                            return "should-cache";
                        });
                    } catch (Exception e) {
                        throw new RuntimeException(e);
                    }
                });

                CompletableFuture<String> f2 = CompletableFuture.supplyAsync(() -> {
                    try {
                        return ctx.step("concurrent-2", () -> {
                            execCount.incrementAndGet();
                            return "should-cache";
                        });
                    } catch (Exception e) {
                        throw new RuntimeException(e);
                    }
                });

                f1.join();
                f2.join();

                ctx.step("concurrent-3", () -> {
                    execCount.incrementAndGet();
                    throw new Exception("Still failing");
                });

                return null;
            });
        });

        assertEquals(4, execCount.get(), "Steps 1 & 2 cached (not re-executed), step 3 attempted again");
    }

    @Test
    @DisplayName("Many concurrent workflows don't interfere with each other")
    void testManyIsolatedWorkflows() throws Exception {
        List<CompletableFuture<String>> futures = new ArrayList<>();
        AtomicInteger totalExec = new AtomicInteger(0);

        // Run 10 concurrent workflows
        for (int i = 0; i < 10; i++) {
            final int workflowNum = i;
            CompletableFuture<String> future = CompletableFuture.supplyAsync(() -> {
                try {
                    return engine.run("isolated-workflow-" + workflowNum, ctx -> {
                        totalExec.incrementAndGet();
                        return ctx.step("step-" + workflowNum, () -> {
                            Thread.sleep(50);
                            return "workflow-" + workflowNum + "-complete";
                        });
                    });
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            });
            futures.add(future);
        }

        // Wait for all to complete
        CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();

        assertEquals(10, totalExec.get(), "All 10 workflows should execute");

        // Verify each workflow has correct result
        for (int i = 0; i < 10; i++) {
            assertEquals("workflow-" + i + "-complete", futures.get(i).join());
        }
    }
}

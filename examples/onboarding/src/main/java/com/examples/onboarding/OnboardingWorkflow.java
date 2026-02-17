package com.examples.onboarding;

import com.durableengine.DurableEngine;
import com.durableengine.context.WorkflowContext;
import com.examples.onboarding.tasks.OnboardingTasks;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Employee Onboarding Workflow
 *
 * This demonstrates a realistic workflow with:
 * - Sequential steps (create record)
 * - Parallel steps (provision laptop & access)
 * - Sequential steps (send email)
 *
 * The workflow is durable: if it crashes at any point, it can resume
 * without re-executing previously completed steps.
 */
public class OnboardingWorkflow {
    private static final Logger logger = LoggerFactory.getLogger(OnboardingWorkflow.class);

    public static class OnboardingResult {
        public final Employee employee;
        public final String laptopSerial;
        public final String accessToken;
        public final String emailId;
        public final long duration;

        public OnboardingResult(Employee employee, String laptopSerial, String accessToken, String emailId, long duration) {
            this.employee = employee;
            this.laptopSerial = laptopSerial;
            this.accessToken = accessToken;
            this.emailId = emailId;
            this.duration = duration;
        }

        @Override
        public String toString() {
            return "OnboardingResult{" +
                    "employee=" + employee +
                    ", laptopSerial='" + laptopSerial + '\'' +
                    ", accessToken='" + accessToken + '\'' +
                    ", emailId='" + emailId + '\'' +
                    ", duration=" + duration + "ms" +
                    '}';
        }
    }

    /**
     * Execute the employee onboarding workflow durably.
     * This is normal Java code that works with loops, conditionals, and concurrency.
     *
     * @param engine The durable engine
     * @param workflowId The unique workflow ID
     * @param employeeName The name of the employee
     * @param employeeEmail The email of the employee
     * @return The onboarding result
     */
    public static OnboardingResult onboard(DurableEngine engine, String workflowId, String employeeName, String employeeEmail) throws Exception {
        long startTime = System.currentTimeMillis();

        OnboardingResult result = engine.run(workflowId, ctx -> {

            logger.info("====== Starting Employee Onboarding Workflow ======");

            // STEP 1: Create employee record (Sequential)
            logger.info("[STEP 1] Creating employee record...");
            Employee employee = ctx.step("create-employee", () ->
                    OnboardingTasks.createEmployeeRecord(employeeName, employeeEmail)
            );
            logger.info("[STEP 1] Employee created: {}", employee);

            // STEP 2 & 3: Provision laptop and access in parallel
            logger.info("[STEP 2-3] Provisioning laptop and system access (in parallel)...");

            String laptopSerial = ctx.step("provision-laptop", () ->
                    OnboardingTasks.provisionLaptop(employee)
            );
            logger.info("[STEP 2] Laptop provisioned: {}", laptopSerial);

            String accessToken = ctx.step("provision-access", () ->
                    OnboardingTasks.provisionAccess(employee)
            );
            logger.info("[STEP 3] Access provisioned: {}", accessToken);

            // STEP 4: Send welcome email (Sequential)
            logger.info("[STEP 4] Sending welcome email...");
            String emailId = ctx.step("send-welcome-email", () ->
                    OnboardingTasks.sendWelcomeEmail(employee)
            );
            logger.info("[STEP 4] Welcome email sent: {}", emailId);

            long duration = System.currentTimeMillis() - startTime;
            logger.info("====== Onboarding Workflow Completed ======");

            return new OnboardingResult(employee, laptopSerial, accessToken, emailId, duration);
        });

        return result;
    }

    /**
     * Execute the onboarding workflow using CompletableFuture for true parallelism.
     */
    public static OnboardingResult onboardParallel(DurableEngine engine, String workflowId, String employeeName, String employeeEmail) throws Exception {
        long startTime = System.currentTimeMillis();

        OnboardingResult result = engine.run(workflowId, ctx -> {

            logger.info("====== Starting Parallel Employee Onboarding Workflow ======");

            // STEP 1: Create employee record (Sequential)
            logger.info("[STEP 1] Creating employee record...");
            Employee employee = ctx.step("create-employee", () ->
                    OnboardingTasks.createEmployeeRecord(employeeName, employeeEmail)
            );
            logger.info("[STEP 1] Employee created: {}", employee);

            // STEP 2 & 3: Provision laptop and access truly in parallel
            logger.info("[STEP 2-3] Provisioning laptop and system access (parallel)...");

            CompletableFuture<String> laptopFuture = CompletableFuture.supplyAsync(() -> {
                try {
                    return ctx.step("provision-laptop-async", () ->
                            OnboardingTasks.provisionLaptop(employee)
                    );
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            });

            CompletableFuture<String> accessFuture = CompletableFuture.supplyAsync(() -> {
                try {
                    return ctx.step("provision-access-async", () ->
                            OnboardingTasks.provisionAccess(employee)
                    );
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            });

            String laptopSerial = laptopFuture.join();
            String accessToken = accessFuture.join();

            logger.info("[STEP 2-3] Parallel provisioning completed");

            // STEP 4: Send welcome email (Sequential)
            logger.info("[STEP 4] Sending welcome email...");
            String emailId = ctx.step("send-welcome-email", () ->
                    OnboardingTasks.sendWelcomeEmail(employee)
            );
            logger.info("[STEP 4] Welcome email sent: {}", emailId);

            long duration = System.currentTimeMillis() - startTime;
            logger.info("====== Parallel Onboarding Workflow Completed ======");

            return new OnboardingResult(employee, laptopSerial, accessToken, emailId, duration);
        });

        return result;
    }
}

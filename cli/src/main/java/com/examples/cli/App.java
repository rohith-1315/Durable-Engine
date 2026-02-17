package com.examples.cli;

import com.durableengine.DurableEngine;
import com.examples.onboarding.OnboardingWorkflow;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.Scanner;

/**
 * CLI Application for Durable Workflow Engine
 *
 * This app demonstrates:
 * 1. Starting a new workflow
 * 2. Simulating a crash (exit) at specific points
 * 3. Resuming the workflow (running again proves durability)
 *
 * Usage:
 *   java -cp target/durable-engine-cli.jar com.examples.cli.App [--resume]
 */
public class App {
    private static final Logger logger = LoggerFactory.getLogger(App.class);
    private static final String DB_PATH = "./workflows.db";
    private static final String WORKFLOW_ID = "onboarding-john-doe";

    public static void main(String[] args) throws Exception {
        boolean isResuming = args.length > 0 && args[0].equals("--resume");

        System.out.println("========================================");
        System.out.println("  Durable Execution Engine - CLI Demo");
        System.out.println("========================================\n");

        DurableEngine engine = new DurableEngine(DB_PATH);

        try {
            if (!isResuming) {
                // Check if workflow already exists
                String dbPath = DB_PATH.replace(" ", "");
                if (java.nio.file.Files.exists(java.nio.file.Paths.get(dbPath))) {
                    System.out.println("Workflow state found!");
                    System.out.println("Run with --resume flag to resume the previous workflow.");
                    System.out.println("Or clear the database to start fresh.\n");

                    System.out.print("Do you want to resume the workflow? (y/n): ");
                    Scanner scanner = new Scanner(System.in);
                    if (scanner.nextLine().toLowerCase().startsWith("y")) {
                        isResuming = true;
                    }
                }

                if (!isResuming) {
                    // Clear previous state
                    System.out.print("Clear previous workflow state? (y/n): ");
                    Scanner scanner = new Scanner(System.in);
                    if (scanner.nextLine().toLowerCase().startsWith("y")) {
                        engine.clearWorkflow(WORKFLOW_ID);
                        System.out.println("Workflow state cleared.\n");
                    }
                }
            }

            // Show menu
            showMenu();

            Scanner scanner = new Scanner(System.in);
            String choice = scanner.nextLine().trim();

            switch (choice) {
                case "1":
                    startOnboarding(engine);
                    break;
                case "2":
                    resumeOnboarding(engine);
                    break;
                case "3":
                    runWithCrashSimulation(engine);
                    break;
                case "4":
                    clearState(engine);
                    break;
                case "5":
                    System.exit(0);
                    break;
                default:
                    System.out.println("Invalid choice!");
            }

        } catch (Exception e) {
            logger.error("Error running workflow", e);
            System.out.println("\nError: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private static void showMenu() {
        System.out.println("\nSelect an option:\n");
        System.out.println("1. Start new onboarding workflow");
        System.out.println("2. Resume onboarding workflow");
        System.out.println("3. Run with crash simulation");
        System.out.println("4. Clear workflow state");
        System.out.println("5. Exit\n");
        System.out.print("Choice (1-5): ");
    }

    private static void startOnboarding(DurableEngine engine) throws Exception {
        System.out.println("\n========== Starting New Workflow ==========\n");

        // Support interactive input
        Scanner scanner = new Scanner(System.in);

        System.out.print("Enter employee name (default: John Doe): ");
        String name = scanner.nextLine().trim();
        if (name.isEmpty()) name = "John Doe";

        System.out.print("Enter employee email (default: john@example.com): ");
        String email = scanner.nextLine().trim();
        if (email.isEmpty()) email = "john@example.com";

        try {
            OnboardingWorkflow.OnboardingResult result =
                    OnboardingWorkflow.onboard(engine, WORKFLOW_ID, name, email);

            System.out.println("\n✓ Workflow completed successfully!");
            System.out.println("Result: " + result);
        } catch (Exception e) {
            System.out.println("\n✗ Workflow failed: " + e.getMessage());
            System.out.println("You can run '--resume' to continue from where it failed.");
            throw e;
        }
    }

    private static void resumeOnboarding(DurableEngine engine) throws Exception {
        System.out.println("\n========== Resuming Workflow ==========\n");
        System.out.println("Attempting to resume workflow from previous state...\n");

        try {
            // Re-run the workflow - it will skip completed steps
            OnboardingWorkflow.OnboardingResult result =
                    OnboardingWorkflow.onboard(engine, WORKFLOW_ID, "John Doe", "john@example.com");

            System.out.println("\n✓ Workflow resumed and completed successfully!");
            System.out.println("Result: " + result);
        } catch (Exception e) {
            System.out.println("\n✗ Workflow failed during resume: " + e.getMessage());
            throw e;
        }
    }

    private static void runWithCrashSimulation(DurableEngine engine) throws Exception {
        System.out.println("\n========== Crash Simulation Demo ==========\n");

        Scanner scanner = new Scanner(System.in);

        System.out.println("This demo will run the workflow and crash at a specific step.");
        System.out.println("\nSteps in the onboarding workflow:");
        System.out.println("  1. Create employee record");
        System.out.println("  2. Provision laptop");
        System.out.println("  3. Provision system access");
        System.out.println("  4. Send welcome email\n");

        System.out.print("At which step should we crash? (1-4): ");
        int crashStep = Integer.parseInt(scanner.nextLine().trim());

        System.out.println("\nStarting workflow... (will crash at step " + crashStep + ")\n");

        try {
            OnboardingWorkflow.OnboardingResult result = engine.run(WORKFLOW_ID, ctx -> {

                logger.info("====== Starting Employee Onboarding Workflow (with crash sim) ======");

                // STEP 1: Create employee record
                logger.info("[STEP 1] Creating employee record...");
                com.examples.onboarding.Employee employee = ctx.step("create-employee", () ->
                        com.examples.onboarding.tasks.OnboardingTasks.createEmployeeRecord("John Doe", "john@example.com")
                );
                logger.info("[STEP 1] Employee created: {}", employee);

                if (crashStep == 1) {
                    System.out.println("\n⚠️  SIMULATING CRASH after step 1!");
                    System.exit(1);
                }

                // STEP 2: Provision laptop
                logger.info("[STEP 2] Provisioning laptop...");
                String laptopSerial = ctx.step("provision-laptop", () ->
                        com.examples.onboarding.tasks.OnboardingTasks.provisionLaptop(employee)
                );
                logger.info("[STEP 2] Laptop provisioned: {}", laptopSerial);

                if (crashStep == 2) {
                    System.out.println("\n⚠️  SIMULATING CRASH after step 2!");
                    System.exit(1);
                }

                // STEP 3: Provision access
                logger.info("[STEP 3] Provisioning system access...");
                String accessToken = ctx.step("provision-access", () ->
                        com.examples.onboarding.tasks.OnboardingTasks.provisionAccess(employee)
                );
                logger.info("[STEP 3] Access provisioned: {}", accessToken);

                if (crashStep == 3) {
                    System.out.println("\n⚠️  SIMULATING CRASH after step 3!");
                    System.exit(1);
                }

                // STEP 4: Send welcome email
                logger.info("[STEP 4] Sending welcome email...");
                String emailId = ctx.step("send-welcome-email", () ->
                        com.examples.onboarding.tasks.OnboardingTasks.sendWelcomeEmail(employee)
                );
                logger.info("[STEP 4] Welcome email sent: {}", emailId);

                return new OnboardingWorkflow.OnboardingResult(employee, laptopSerial, accessToken, emailId, 0);
            });

            System.out.println("\n✓ Workflow completed!");
        } catch (Exception e) {
            System.out.println("\nWorkflow execution failed (expected in crash simulation)");
        }

        System.out.println("\nNow run with --resume flag to demonstrate durability:");
        System.out.println("  java -cp target/durable-engine-cli.jar com.examples.cli.App --resume\n");
    }

    private static void clearState(DurableEngine engine) throws Exception {
        System.out.println("\n========== Clearing Workflow State ==========\n");
        Scanner scanner = new Scanner(System.in);
        System.out.print("Are you sure you want to clear the workflow state? (y/n): ");

        if (scanner.nextLine().trim().toLowerCase().startsWith("y")) {
            engine.clearWorkflow(WORKFLOW_ID);
            System.out.println("Workflow state cleared.");
        } else {
            System.out.println("Cancelled.");
        }
    }
}

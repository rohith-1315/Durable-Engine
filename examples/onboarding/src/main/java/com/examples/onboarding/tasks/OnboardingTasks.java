package com.examples.onboarding.tasks;

import com.examples.onboarding.Employee;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.UUID;

/**
 * Simulated tasks for employee onboarding.
 * Each task simulates an I/O operation (API call, DB write, etc.)
 */
public class OnboardingTasks {
    private static final Logger logger = LoggerFactory.getLogger(OnboardingTasks.class);

    /**
     * Step 1: Create employee record in the system
     */
    public static Employee createEmployeeRecord(String name, String email) throws Exception {
        logger.info("Creating employee record: name={}, email={}", name, email);

        // Simulate I/O operation (e.g., API call to HR system)
        Thread.sleep(1000);

        String employeeId = UUID.randomUUID().toString();
        Employee employee = new Employee(employeeId, name, email);

        logger.info("Employee record created: {}", employee);
        return employee;
    }

    /**
     * Step 2: Provision a laptop for the employee
     */
    public static String provisionLaptop(Employee employee) throws Exception {
        logger.info("Provisioning laptop for employee: {}", employee.getName());

        // Simulate I/O operation (e.g., API call to IT system)
        Thread.sleep(2000);

        String laptopModel = "MacBook Pro (M3)";
        String serialNumber = UUID.randomUUID().toString();

        logger.info("Laptop provisioned: model={}, serial={}", laptopModel, serialNumber);
        employee.setLaptopProvisioned(true);

        return serialNumber;
    }

    /**
     * Step 3: Provision system access (VPN, SSO, etc.)
     */
    public static String provisionAccess(Employee employee) throws Exception {
        logger.info("Provisioning system access for employee: {}", employee.getName());

        // Simulate I/O operation (e.g., API call to IAM system)
        Thread.sleep(1500);

        String accessToken = UUID.randomUUID().toString();

        logger.info("System access provisioned: token={}", accessToken);
        employee.setAccessProvisioned(true);

        return accessToken;
    }

    /**
     * Step 4: Send welcome email
     */
    public static String sendWelcomeEmail(Employee employee) throws Exception {
        logger.info("Sending welcome email to: {}", employee.getEmail());

        // Simulate I/O operation (e.g., API call to email service)
        Thread.sleep(800);

        String emailId = UUID.randomUUID().toString();

        logger.info("Welcome email sent: emailId={}", emailId);
        return emailId;
    }
}

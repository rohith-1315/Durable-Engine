package com.examples.onboarding;

/**
 * Represents an employee being onboarded.
 */
public class Employee {
    private final String id;
    private final String name;
    private final String email;
    private boolean laptopProvisioned;
    private boolean accessProvisioned;

    public Employee(String id, String name, String email) {
        this.id = id;
        this.name = name;
        this.email = email;
        this.laptopProvisioned = false;
        this.accessProvisioned = false;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getEmail() {
        return email;
    }

    public boolean isLaptopProvisioned() {
        return laptopProvisioned;
    }

    public void setLaptopProvisioned(boolean laptopProvisioned) {
        this.laptopProvisioned = laptopProvisioned;
    }

    public boolean isAccessProvisioned() {
        return accessProvisioned;
    }

    public void setAccessProvisioned(boolean accessProvisioned) {
        this.accessProvisioned = accessProvisioned;
    }

    @Override
    public String toString() {
        return "Employee{" +
                "id='" + id + '\'' +
                ", name='" + name + '\'' +
                ", email='" + email + '\'' +
                ", laptopProvisioned=" + laptopProvisioned +
                ", accessProvisioned=" + accessProvisioned +
                '}';
    }
}

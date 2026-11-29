package models;

public class Employee extends User {
    public Employee(String id, String name, String email, String password) {
        super(id, name, email, password, "EMPLOYEE");
    }

    @Override
    public void displayRoleBanner() {
        System.out.println("=== EMPLOYEE PORTAL | Logged in as: " + getName() + " ===");
    }
}

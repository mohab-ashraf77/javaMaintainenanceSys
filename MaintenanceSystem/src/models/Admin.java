package models;

public class Admin extends User {
    public Admin(String id, String name, String email, String password) {
        super(id, name, email, password, "ADMIN");
    }

    @Override
    public void displayRoleBanner() {
        System.out.println("=== ADMIN DASHBOARD | Logged in as: " + getName() + " ===");
    }
}

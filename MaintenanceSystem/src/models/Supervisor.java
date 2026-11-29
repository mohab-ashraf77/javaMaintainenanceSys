package models;

public class Supervisor extends User {
    public Supervisor(String id, String name, String email, String password) {
        super(id, name, email, password, "SUPERVISOR");
    }

    @Override
    public void displayRoleBanner() {
        System.out.println("=== SUPERVISOR DASHBOARD | Logged in as: " + getName() + " ===");
    }
}

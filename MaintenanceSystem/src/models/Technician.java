package models;

public class Technician extends User {
    private String specialty;

    public Technician(String id, String name, String email, String password, String specialty) {
        super(id, name, email, password, "TECHNICIAN");
        this.specialty = specialty;
    }

    public String getSpecialty() { return specialty; }
    public void setSpecialty(String specialty) { this.specialty = specialty; }

    @Override
    public void displayRoleBanner() {
        System.out.println("=== TECHNICIAN DASHBOARD (" + specialty + ") | Logged in as: " + getName() + " ===");
    }
}

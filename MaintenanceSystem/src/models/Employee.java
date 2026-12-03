package models;

import ui.Theme;

public class Employee extends User {
    public Employee(String id, String name, String email, String password) {
        super(id, name, email, password, "EMPLOYEE");
    }

    @Override
    public void displayRoleBanner() {
        Theme.printHeader("EMPLOYEE PORTAL | Logged in as: " + getName());
    }
}

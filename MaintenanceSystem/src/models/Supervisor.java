package models;

import ui.Theme;

public class Supervisor extends User {
    public Supervisor(String id, String name, String email, String password) {
        super(id, name, email, password, "SUPERVISOR");
    }

    @Override
    public void displayRoleBanner() {
        Theme.printHeader("SUPERVISOR DASHBOARD | Logged in as: " + getName());
    }
}

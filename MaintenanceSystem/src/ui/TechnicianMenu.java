package ui;

import models.Technician;
import store.DataStore;

public class TechnicianMenu {
    private final DataStore store;

    public TechnicianMenu(DataStore store) {
        this.store = store;
    }

    public void show(Technician currentUser) {
        // TODO (Mohab): Implement Technician console menu using Theme.
        // Include an option for ProfileMenu(store).show(currentUser).
    }
}

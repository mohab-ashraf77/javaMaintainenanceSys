package ui;

import models.Supervisor;
import store.DataStore;

public class SupervisorMenu {
    private final DataStore store;

    public SupervisorMenu(DataStore store) {
        this.store = store;
    }

    public void show(Supervisor currentUser) {
        // TODO (Mohab): Implement Supervisor console menu using Theme.
        // Include options for ReportMenu(store).showSupervisorReports() and ProfileMenu(store).show(currentUser).
    }
}

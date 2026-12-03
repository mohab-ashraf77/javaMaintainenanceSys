package ui;

import models.Admin;
import store.DataStore;

public class AdminMenu {
    private final DataStore store;

    public AdminMenu(DataStore store) {
        this.store = store;
    }

    public void show(Admin currentUser) {
        // TODO (Haidy): Implement Admin console menu using Theme.
        // Include options for ReportMenu(store).showAdminReports() and ProfileMenu(store).show(currentUser).
    }
}

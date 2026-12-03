package ui;

import models.Employee;
import store.DataStore;

public class EmployeeMenu {
    private final DataStore store;

    public EmployeeMenu(DataStore store) {
        this.store = store;
    }

    public void show(Employee currentUser) {
        // TODO (Malak): Implement Employee console menu using Theme.
        // Include an option for ProfileMenu(store).show(currentUser).
    }
}

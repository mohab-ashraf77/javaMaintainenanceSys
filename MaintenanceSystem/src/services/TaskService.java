package services;

import store.DataStore;

public class TaskService {
    private final DataStore store;

    public TaskService(DataStore store) {
        this.store = store;
    }

    // TODO (Mohab): Implement task assignment, reassignment, status updates, and work logs
}

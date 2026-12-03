package services;

import store.DataStore;

public class AdminService {
    private final DataStore store;

    public AdminService(DataStore store) {
        this.store = store;
    }

    // TODO (Haidy): Implement CRUD & search for users, requestTypes, and taskPhases
    // Note: Protect core phases (TaskPhase.isCorePhaseName(phase.getName())) from deletion or renaming.
}

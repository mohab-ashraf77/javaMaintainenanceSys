package services;

import store.DataStore;

public class RequestService {
    private final DataStore store;

    public RequestService(DataStore store) {
        this.store = store;
    }

    // TODO (Malak): Implement create, update, cancel, and track maintenance requests
    // Note: Generate REQ-XXXX codes by scanning store.getRequests() for the max numeric suffix + 1 (not an in-memory counter).
}

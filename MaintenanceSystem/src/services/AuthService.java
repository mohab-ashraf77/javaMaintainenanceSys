package services;

import store.DataStore;

public class AuthService {
    private final DataStore store;

    public AuthService(DataStore store) {
        this.store = store;
    }

    // TODO (Ebrahim): Implement login, logout, and profile update (locking ID)
}

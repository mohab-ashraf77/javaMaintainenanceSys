package services;

import models.User;
import store.DataStore;

public class AuthService {
    private final DataStore store;

    public AuthService(DataStore store) {
        this.store = store;
    }

    public User login(String idOrEmail, String password) {
        // TODO (Ebrahim): Authenticate by user ID or email + password
        return null;
    }

    public boolean updateProfile(User user, String newName, String newEmail, String newPassword) {
        // TODO (Ebrahim): Update name, email, and password while keeping user.getId() read-only
        return false;
    }
}

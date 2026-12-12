package services;

import models.User;
import store.DataStore;

public class AuthService {
    private final DataStore store;
    private User currentUser;

    public AuthService(DataStore store) {
        this.store = store;
        this.currentUser = null;
    }

    public User login(String idOrEmail, String password) {
        if (idOrEmail == null || idOrEmail.trim().isEmpty() || password == null) {
            return null;
        }

        String cleanInput = idOrEmail.trim();

        // 1. محاولة البحث بالـ ID باستخدام الدالة الجاهزة في DataStore
        User targetUser = store.findUserById(cleanInput);

        // 2. إذا لم نجده بالـ ID، نبحث بالـ Email في القائمة
        if (targetUser == null) {
            for (User u : store.getUsers()) {
                if (u.getEmail() != null && u.getEmail().equalsIgnoreCase(cleanInput)) {
                    targetUser = u;
                    break;
                }
            }
        }

        // 3. التحقق من كلمة المرور
        if (targetUser != null && targetUser.getPassword().equals(password)) {
            this.currentUser = targetUser;
            return targetUser;
        }

        return null;
    }

    public void logout() {
        this.currentUser = null;
    }

    public User getCurrentUser() {
        return this.currentUser;
    }

    public boolean updateProfile(User user, String newName, String newEmail, String newPassword) {
        if (user == null) {
            return false;
        }

        if (newName != null && !newName.trim().isEmpty()) {
            user.setName(newName.trim());
        }

        if (newEmail != null && !newEmail.trim().isEmpty()) {
            String trimmedEmail = newEmail.trim();
            for (User existingUser : store.getUsers()) {
                if (!existingUser.getId().equalsIgnoreCase(user.getId()) &&
                    existingUser.getEmail() != null &&
                    existingUser.getEmail().equalsIgnoreCase(trimmedEmail)) {
                    return false; // الإيميل مستخدم لحساب آخر
                }
            }
            user.setEmail(trimmedEmail);
        }

        if (newPassword != null && !newPassword.trim().isEmpty()) {
            user.setPassword(newPassword);
        }

        // user.getId() read-only
        return true;
    }
}

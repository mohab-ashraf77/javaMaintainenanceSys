package services;

import models.Admin;
import models.Employee;
import models.Supervisor;
import models.Technician;
import models.User;
import store.DataStore;
import ui.AdminMenu;
import ui.EmployeeMenu;
import ui.SupervisorMenu;
import ui.TechnicianMenu;

/**
 * Service handling authentication, active session state, role-based access
 * control & menu routing, and user profile management.
 */
public class AuthService {
    private final DataStore store;
    private User currentUser;

    public AuthService(DataStore store) {
        if (store == null) {
            throw new IllegalArgumentException("DataStore cannot be null.");
        }
        this.store = store;
    }

    // =========================================================================
    // Login, Logout & Active Session State
    // =========================================================================

    /**
     * Authenticates a user by ID or email (case-insensitive) and password,
     * setting the active session user on success.
     */
    public User login(String idOrEmail, String password) {
        if (idOrEmail == null || idOrEmail.isBlank() || password == null || password.isEmpty()) {
            return null;
        }
        String key = idOrEmail.trim();
        for (User user : store.getUsers()) {
            boolean matchesId = user.getId() != null && user.getId().equalsIgnoreCase(key);
            boolean matchesEmail = user.getEmail() != null && user.getEmail().equalsIgnoreCase(key);
            if ((matchesId || matchesEmail) && password.equals(user.getPassword())) {
                this.currentUser = user;
                return user;
            }
        }
        return null;
    }

    /**
     * Clears the active authenticated session.
     */
    public void logout() {
        this.currentUser = null;
    }

    public User getCurrentUser() {
        return currentUser;
    }

    public boolean isLoggedIn() {
        return currentUser != null;
    }

    // =========================================================================
    // Role-Based Access Control & Menu Routing
    // =========================================================================

    /**
     * Enforces that an active user is logged in and routes them to their
     * role-specific menu.
     */
    public void routeActiveUser() {
        routeActiveUser(null);
    }

    public void routeActiveUser(Runnable onLogout) {
        if (currentUser == null) {
            throw new IllegalStateException("No active session. Please log in first.");
        }
        routeToRoleMenu(currentUser, onLogout);
    }

    /**
     * Invokes user.displayRoleBanner() polymorphically and routes the user
     * strictly to AdminMenu, SupervisorMenu, TechnicianMenu, or EmployeeMenu.
     */
    public void routeToRoleMenu(User user) {
        routeToRoleMenu(user, null);
    }

    public void routeToRoleMenu(User user, Runnable onLogout) {
        if (user == null) {
            throw new IllegalArgumentException("User cannot be null.");
        }
        if (store.findUserById(user.getId()) == null) {
            throw new SecurityException("Access denied: User " + user.getId() + " is not registered in DataStore.");
        }

        user.displayRoleBanner();

        if (user instanceof Admin admin && "ADMIN".equalsIgnoreCase(user.getRole())) {
            new AdminMenu(store).show(admin, onLogout);
        } else if (user instanceof Supervisor supervisor && "SUPERVISOR".equalsIgnoreCase(user.getRole())) {
            new SupervisorMenu(store).show(supervisor, onLogout);
        } else if (user instanceof Technician technician && "TECHNICIAN".equalsIgnoreCase(user.getRole())) {
            new TechnicianMenu(store).show(technician, onLogout);
        } else if (user instanceof Employee employee && "EMPLOYEE".equalsIgnoreCase(user.getRole())) {
            new EmployeeMenu(store).show(employee, onLogout);
        } else {
            throw new SecurityException("Access denied: Unrecognized or mismatched user role '" + user.getRole() + "'.");
        }
    }

    public boolean hasRole(String expectedRole) {
        return currentUser != null
                && expectedRole != null
                && currentUser.getRole() != null
                && currentUser.getRole().equalsIgnoreCase(expectedRole.trim());
    }

    public void requireRole(String expectedRole) {
        if (!isLoggedIn()) {
            throw new SecurityException("Authentication required.");
        }
        if (!hasRole(expectedRole)) {
            throw new SecurityException("Access denied: Role '" + expectedRole + "' required.");
        }
    }

    // =========================================================================
    // Profile Management (ID Locked Read-Only)
    // =========================================================================

    /**
     * Updates the given user's name, email, and password while keeping
     * user.getId() read-only. Returns true on success, false on invalid input.
     */
    public boolean updateProfile(User user, String newName, String newEmail, String newPassword) {
        if (user == null || user.getId() == null || store.findUserById(user.getId()) == null) {
            return false;
        }
        if (newName == null || newName.isBlank()
                || newEmail == null || newEmail.isBlank()
                || newPassword == null || newPassword.isBlank()) {
            return false;
        }

        String trimmedEmail = newEmail.trim();
        if (!trimmedEmail.contains("@") || trimmedEmail.startsWith("@") || trimmedEmail.endsWith("@")) {
            return false;
        }

        for (User existing : store.getUsers()) {
            if (!existing.getId().equalsIgnoreCase(user.getId())
                    && existing.getEmail() != null
                    && existing.getEmail().equalsIgnoreCase(trimmedEmail)) {
                return false;
            }
        }

        user.setName(newName.trim());
        user.setEmail(trimmedEmail);
        user.setPassword(newPassword);
        return true;
    }

    public boolean updateActiveProfile(String newName, String newEmail, String newPassword) {
        if (currentUser == null) {
            return false;
        }
        return updateProfile(currentUser, newName, newEmail, newPassword);
    }
}

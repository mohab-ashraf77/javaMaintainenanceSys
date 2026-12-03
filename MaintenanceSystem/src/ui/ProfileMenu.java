package ui;

import models.User;
import services.AuthService;
import store.DataStore;

/**
 * Shared profile screen accessible from every role menu.
 * Owner: Ebrahim
 */
public class ProfileMenu {
    private final AuthService authService;

    public ProfileMenu(DataStore store) {
        this.authService = new AuthService(store);
    }

    public void show(User currentUser) {
        if (currentUser == null) return;

        Theme.printHeader("My Profile");
        Theme.printKeyValue("User ID (Locked)", currentUser.getId());
        Theme.printKeyValue("Role", currentUser.getRole());
        Theme.printKeyValue("Name", currentUser.getName());
        Theme.printKeyValue("Email", currentUser.getEmail());
        Theme.printDivider();

        if (!Theme.promptConfirm("Update your profile details?")) {
            return;
        }

        String newName = Theme.promptOptionalString("New Name", currentUser.getName());
        String newEmail = Theme.promptOptionalString("New Email", currentUser.getEmail());
        String newPassword = Theme.promptOptionalString("New Password (Enter to keep current)", currentUser.getPassword());

        if (authService.updateProfile(currentUser, newName, newEmail, newPassword)) {
            Theme.printSuccess("Profile updated successfully.");
        } else {
            Theme.printError("Could not update profile. Please verify your inputs.");
        }
        Theme.pause();
    }
}

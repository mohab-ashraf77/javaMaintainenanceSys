import models.*;
import services.AuthService;
import store.DataStore;
import ui.Theme;

public class Main {
    public static void main(String[] args) {
        // أزل التعليق عن السطر التالي فقط إذا ظهرت رموز ألوان غريبة مثل [36m في شاشة NetBeans
        // Theme.setColorsEnabled(false);

        DataStore store = new DataStore();
        AuthService authService = new AuthService(store);

        // 1. تحميل البيانات عند تشغيل النظام (ربط شغل مرام)
        initializeSystemData(store);

        // 2. طباعة البانر الرئيسي للنظام مرة واحدة عند التشغيل
        Theme.printAppBanner();

        // 3. حلقة التشغيل الرئيسية (Login / Exit)
        boolean isRunning = true;
        while (isRunning) {
            Theme.printMenu(
                "Main Portal",
                "Exit System",
                "Login"
            );

            int choice = Theme.promptInt("Choose an option", 0, 1);

            switch (choice) {
                case 1 -> handleLogin(store, authService);
                case 0 -> {
                    saveAndExit(store);
                    isRunning = false;
                }
            }
        }
    }

    private static void initializeSystemData(DataStore store) {
        // TODO (Integration with Maram): Uncomment when FileStorageService & DataSeeder are pushed
        // FileStorageService storageService = new FileStorageService();
        // DataStore loaded = storageService.load();
        // if (loaded != null) {
        //     store.copyFrom(loaded);
        //     Theme.printInfo("Loaded " + store.getRequests().size() + " requests from data.ser.");
        // } else {
        //     new DataSeeder(store).seed();
        //     Theme.printInfo("Initialized default system data.");
        // }

        // --- بيانات مؤقتة لاختبار شغلك الآن (احذفها عند دمج كود مرام) ---
        if (store.getUsers().isEmpty()) {
            store.getUsers().add(new Admin("ADM-1", "System Admin", "admin@system.com", "1234"));
        }
    }

    private static void handleLogin(DataStore store, AuthService authService) {
        Theme.printHeader("User Login");
        String idOrEmail = Theme.promptString("Enter User ID or Email");
        String password = Theme.promptString("Enter Password");

        User loggedInUser = authService.login(idOrEmail, password);

        if (loggedInUser == null) {
            Theme.printError("Login failed: Invalid ID/Email or password.");
            Theme.pause();
            return;
        }

        // استدعاء البانر الخاص بالدور باستخدام الـ Polymorphism
        loggedInUser.displayRoleBanner();

        // الدخول في جلسة المستخدم النشطة
        runUserSession(store, authService);
    }

    private static void runUserSession(DataStore store, AuthService authService) {
        while (authService.getCurrentUser() != null) {
            User currentUser = authService.getCurrentUser();

            Theme.printMenu(
                currentUser.getRole() + " Session (" + currentUser.getName() + ")",
                "Logout",
                "Open " + currentUser.getRole() + " Dashboard",
                "Update My Profile"
            );

            int choice = Theme.promptInt("Choose an option", 0, 2);

            switch (choice) {
                case 1 -> routeToRoleMenu(store, currentUser);
                case 2 -> handleUpdateProfile(authService, currentUser);
                case 0 -> {
                    authService.logout();
                    Theme.printSuccess("Logged out successfully.");
                    Theme.pause();
                }
            }
        }
    }

    private static void routeToRoleMenu(DataStore store, User user) {
        // التوجيه الصارم حسب نوع الكائن (Role-Based Access Control)
        if (user instanceof Admin admin) {
            // TODO (Integration with Haidy): new AdminMenu(store, admin).show();
            Theme.printInfo("Routing to AdminMenu (Owned by Haidy)...");
            Theme.pause();
        } else if (user instanceof Supervisor supervisor) {
            // TODO (Integration with Mohab): new SupervisorMenu(store, supervisor).show();
            Theme.printInfo("Routing to SupervisorMenu (Owned by Mohab)...");
            Theme.pause();
        } else if (user instanceof Technician technician) {
            // TODO (Integration with Mohab): new TechnicianMenu(store, technician).show();
            Theme.printInfo("Routing to TechnicianMenu (Owned by Mohab)...");
            Theme.pause();
        } else if (user instanceof Employee employee) {
            // TODO (Integration with Malak): new EmployeeMenu(store, employee).show();
            Theme.printInfo("Routing to EmployeeMenu (Owned by Malak)...");
            Theme.pause();
        } else {
            Theme.printError("Unrecognized user role.");
            Theme.pause();
        }
    }

    private static void handleUpdateProfile(AuthService authService, User user) {
        Theme.printHeader("Update Profile");
        Theme.printKeyValue("User ID (Read-Only)", user.getId());
        Theme.printKeyValue("Role", user.getRole());
        Theme.printDivider();

        // استخدام promptOptionalString للاحتفاظ بالقيمة القديمة عند الضغط على Enter
        String newName = Theme.promptOptionalString("New Name", user.getName());
        String newEmail = Theme.promptOptionalString("New Email", user.getEmail());
        String newPassword = Theme.promptOptionalString("New Password", "********");

        // إذا لم يكتب المستخدم كلمة مرور جديدة، نمرر null لكي لا تصبح كلمة المرور "********"
        String finalPassword = newPassword.equals("********") ? null : newPassword;

        if (!Theme.promptConfirm("Save profile changes?")) {
            Theme.printWarning("Profile update canceled.");
            Theme.pause();
            return;
        }

        try {
            boolean isUpdated = authService.updateProfile(user, newName, newEmail, finalPassword);
            if (isUpdated) {
                Theme.printSuccess("Profile updated successfully!");
            } else {
                Theme.printError("Failed to update profile: Email may already be in use.");
            }
        } catch (IllegalArgumentException e) {
            Theme.printError(e.getMessage());
        }

        Theme.pause();
    }

    private static void saveAndExit(DataStore store) {
        // TODO (Integration with Maram): Uncomment when FileStorageService is pushed
        // new FileStorageService().save(store);
        Theme.printSuccess("System data saved. Goodbye!");
    }
}

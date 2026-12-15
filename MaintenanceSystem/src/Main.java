import models.User;
import services.AuthService;
import services.DataSeeder;
import services.FileStorageService;
import store.DataStore;
import ui.Theme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.io.File;

/**
 * Application entry point launching the Swing Login window and routing
 * authenticated users through AuthService to their role-specific Swing dashboard.
 */
public class Main {
    public static void main(String[] args) {
        DataStore store = new DataStore();
        FileStorageService storage = new FileStorageService();
        File dataFile = new File("data.txt");

        if (!dataFile.exists() || !storage.load(store) || store.getUsers().isEmpty()) {
            new DataSeeder().seed(store);
            storage.save(store);
        }

        Theme.runOnEdt(() -> showLoginWindow(store));
    }

    private static void showLoginWindow(DataStore store) {
        AuthService authService = new AuthService(store);

        JFrame frame = Theme.createFrame("Login", 540, 440);
        frame.setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        frame.setResizable(false);

        frame.add(Theme.createTopBar(
                "Maintenance & Service Request System",
                "Sign in with your User ID or Email"
        ), BorderLayout.NORTH);

        JPanel center = new JPanel(new BorderLayout(12, 12));
        center.setBackground(Theme.BG_CANVAS);
        center.setBorder(new EmptyBorder(18, 24, 18, 24));

        JPanel formCard = Theme.createCardPanel("Account Login");
        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 6, 6, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        JTextField userField = Theme.createTextField(20);
        JPasswordField passField = Theme.createPasswordField(20);

        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.weightx = 0.32;
        JLabel uLbl = new JLabel("ID or Email:");
        uLbl.setFont(Theme.FONT_BOLD);
        form.add(uLbl, gbc);

        gbc.gridx = 1;
        gbc.weightx = 0.68;
        form.add(userField, gbc);

        gbc.gridx = 0;
        gbc.gridy = 1;
        gbc.weightx = 0.32;
        JLabel pLbl = new JLabel("Password:");
        pLbl.setFont(Theme.FONT_BOLD);
        form.add(pLbl, gbc);

        gbc.gridx = 1;
        gbc.weightx = 0.68;
        form.add(passField, gbc);

        JButton loginBtn = Theme.createPrimaryButton("Sign In");
        gbc.gridx = 1;
        gbc.gridy = 2;
        gbc.anchor = GridBagConstraints.EAST;
        form.add(loginBtn, gbc);

        formCard.add(form, BorderLayout.CENTER);
        center.add(formCard, BorderLayout.CENTER);

        JPanel demoCard = Theme.createCardPanel("Quick Demo Accounts");
        JPanel quickBtns = new JPanel(new GridLayout(1, 4, 8, 0));
        quickBtns.setOpaque(false);
        JButton empBtn = Theme.createSecondaryButton("Employee (U2)");
        JButton supBtn = Theme.createSecondaryButton("Supervisor (U3)");
        JButton techBtn = Theme.createSecondaryButton("Tech (U4)");
        JButton adminBtn = Theme.createSecondaryButton("Admin (U1)");
        empBtn.addActionListener(e -> { userField.setText("employee@test.com"); passField.setText("emp123"); });
        supBtn.addActionListener(e -> { userField.setText("supervisor@test.com"); passField.setText("sup123"); });
        techBtn.addActionListener(e -> { userField.setText("ali@test.com"); passField.setText("tech123"); });
        adminBtn.addActionListener(e -> { userField.setText("admin@test.com"); passField.setText("admin123"); });
        quickBtns.add(empBtn);
        quickBtns.add(supBtn);
        quickBtns.add(techBtn);
        quickBtns.add(adminBtn);
        demoCard.add(quickBtns, BorderLayout.CENTER);
        center.add(demoCard, BorderLayout.SOUTH);

        frame.add(center, BorderLayout.CENTER);

        Runnable doLogin = () -> {
            User user = authService.login(userField.getText(), new String(passField.getPassword()));
            if (user == null) {
                Theme.showError(frame, "Invalid ID/Email or password.");
                return;
            }
            frame.dispose();
            authService.routeActiveUser(() -> {
                authService.logout();
                showLoginWindow(store);
            });
        };

        loginBtn.addActionListener(e -> doLogin.run());
        passField.addActionListener(e -> doLogin.run());
        frame.getRootPane().setDefaultButton(loginBtn);
        frame.setVisible(true);
    }
}

package ui;

import models.User;
import services.AuthService;
import store.DataStore;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

/**
 * Shared Swing profile dialog accessible from every role menu.
 */
public class ProfileMenu {
    private final DataStore store;
    private final AuthService authService;

    public ProfileMenu(DataStore store) {
        this.store = store;
        this.authService = new AuthService(store);
    }

    public void show(User currentUser) {
        show(null, currentUser);
    }

    public void show(Component parent, User currentUser) {
        if (currentUser == null) return;
        Theme.runOnEdt(() -> openDialog(parent, currentUser));
    }

    private void openDialog(Component parent, User currentUser) {
        Window owner = parent != null ? SwingUtilities.getWindowAncestor(parent) : null;
        JDialog dialog = new JDialog(owner, "My Profile", Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setSize(460, 360);
        dialog.setResizable(false);
        dialog.setLocationRelativeTo(parent);
        dialog.setLayout(new BorderLayout());

        dialog.add(Theme.createTopBar("My Profile", "Update your personal details (User ID is read-only)"), BorderLayout.NORTH);

        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(Theme.BG_SURFACE);
        form.setBorder(new EmptyBorder(18, 22, 12, 22));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 6, 6, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        JTextField idField = Theme.createTextField(20);
        idField.setText(currentUser.getId());
        idField.setEditable(false);
        idField.setBackground(Theme.BG_ROW_ALT);

        JTextField roleField = Theme.createTextField(20);
        roleField.setText(currentUser.getRole());
        roleField.setEditable(false);
        roleField.setBackground(Theme.BG_ROW_ALT);

        JTextField nameField = Theme.createTextField(20);
        nameField.setText(currentUser.getName());

        JTextField emailField = Theme.createTextField(20);
        emailField.setText(currentUser.getEmail());

        JPasswordField passwordField = Theme.createPasswordField(20);
        passwordField.setText(currentUser.getPassword());

        addRow(form, gbc, 0, "User ID (Locked)", idField);
        addRow(form, gbc, 1, "Role", roleField);
        addRow(form, gbc, 2, "Name", nameField);
        addRow(form, gbc, 3, "Email", emailField);
        addRow(form, gbc, 4, "Password", passwordField);

        dialog.add(form, BorderLayout.CENTER);

        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 12));
        footer.setBackground(Theme.BG_CANVAS);
        JButton cancelBtn = Theme.createSecondaryButton("Cancel");
        JButton saveBtn = Theme.createPrimaryButton("Save Changes");

        cancelBtn.addActionListener(e -> dialog.dispose());
        saveBtn.addActionListener(e -> {
            String newName = nameField.getText();
            String newEmail = emailField.getText();
            String newPass = new String(passwordField.getPassword());
            if (authService.updateProfile(currentUser, newName, newEmail, newPass)) {
                Theme.saveStoreQuietly(store);
                Theme.showSuccess(dialog, "Profile updated successfully.");
                dialog.dispose();
            } else {
                Theme.showError(dialog, "Could not update profile. Ensure name, valid unique email, and password are provided.");
            }
        });

        footer.add(cancelBtn);
        footer.add(saveBtn);
        dialog.add(footer, BorderLayout.SOUTH);
        dialog.setVisible(true);
    }

    private void addRow(JPanel panel, GridBagConstraints gbc, int row, String label, JComponent field) {
        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.weightx = 0.35;
        JLabel lbl = new JLabel(label + ":");
        lbl.setFont(Theme.FONT_BOLD);
        lbl.setForeground(Theme.TEXT_PRIMARY);
        panel.add(lbl, gbc);

        gbc.gridx = 1;
        gbc.weightx = 0.65;
        panel.add(field, gbc);
    }
}

package ui;

import models.Admin;
import models.MaintenanceRequest;
import models.RequestType;
import models.TaskPhase;
import models.Technician;
import models.User;
import services.AdminService;
import services.TaskService;
import store.DataStore;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.List;

/**
 * Swing GUI dashboard for Admins to manage Users, RequestTypes, TaskPhases
 * (protecting core phases and safely toggling isTerminal), inspect all requests,
 * and view Admin reports.
 */
public class AdminMenu {
    private final DataStore store;
    private final AdminService adminService;
    private final TaskService taskService;

    public AdminMenu(DataStore store) {
        this.store = store;
        this.adminService = new AdminService(store);
        this.taskService = new TaskService(store);
    }

    public void show(Admin currentUser) {
        show(currentUser, null);
    }

    public void show(Admin currentUser, Runnable onLogout) {
        if (currentUser == null) {
            return;
        }
        Theme.runOnEdt(() -> new AdminDashboardFrame(currentUser, onLogout).setVisible(true));
    }

    private class AdminDashboardFrame extends JFrame {
        private final Admin currentUser;

        private final DefaultTableModel usersModel;
        private final JTable usersTable;
        private final JTextField userSearchField;

        private final DefaultTableModel typesModel;
        private final JTable typesTable;
        private final JTextField typeSearchField;

        private final DefaultTableModel phasesModel;
        private final JTable phasesTable;
        private final JTextField phaseSearchField;

        private final DefaultTableModel requestsModel;
        private final JTable requestsTable;
        private final JPanel requestDetailContainer;

        AdminDashboardFrame(Admin currentUser, Runnable onLogout) {
            super("Admin Portal — Maintenance & Service Request System");
            this.currentUser = currentUser;

            setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
            setSize(1120, 740);
            setMinimumSize(new Dimension(920, 620));
            setLocationRelativeTo(null);
            getContentPane().setBackground(Theme.BG_CANVAS);
            setLayout(new BorderLayout());

            addWindowListener(new WindowAdapter() {
                @Override
                public void windowClosing(WindowEvent e) {
                    Theme.saveStoreQuietly(store);
                    if (onLogout != null) {
                        onLogout.run();
                    }
                }
            });

            JButton reportsBtn = Theme.createHeaderButton("Admin Reports");
            JButton profileBtn = Theme.createHeaderButton("My Profile");
            JButton logoutBtn = Theme.createDangerButton("Logout");
            reportsBtn.addActionListener(e -> new ReportMenu(store).showAdminReports(this));
            profileBtn.addActionListener(e -> {
                new ProfileMenu(store).show(this, currentUser);
                refreshAll();
            });
            logoutBtn.addActionListener(e -> {
                Theme.saveStoreQuietly(store);
                dispose();
                if (onLogout != null) {
                    onLogout.run();
                }
            });

            add(Theme.createTopBar(
                    "Admin Dashboard",
                    "Logged in as: " + currentUser.getName() + " (" + currentUser.getId() + ")",
                    reportsBtn, profileBtn, logoutBtn
            ), BorderLayout.NORTH);

            JTabbedPane tabs = new JTabbedPane();
            tabs.setBorder(new EmptyBorder(12, 14, 14, 14));

            usersModel = Theme.createNonEditableTableModel("ID", "Name", "Role", "Email", "Specialty");
            usersTable = Theme.createStyledTable(usersModel);
            userSearchField = Theme.createTextField(16);
            tabs.addTab("Users", buildUsersTab());

            typesModel = Theme.createNonEditableTableModel("ID", "Name", "Description");
            typesTable = Theme.createStyledTable(typesModel);
            typeSearchField = Theme.createTextField(16);
            tabs.addTab("Request Types", buildTypesTab());

            phasesModel = Theme.createNonEditableTableModel("ID", "Name", "Terminal", "Protection");
            phasesTable = Theme.createStyledTable(phasesModel);
            phaseSearchField = Theme.createTextField(16);
            tabs.addTab("Task Phases", buildPhasesTab());

            requestsModel = Theme.createNonEditableTableModel("Code", "Title", "Type", "Employee", "Technician", "Phase", "Created");
            requestsTable = Theme.createStyledTable(requestsModel);
            Theme.applyPhaseColumnRenderer(requestsTable, 5);
            requestDetailContainer = Theme.createCardPanel("Request Audit Trail");
            tabs.addTab("All Requests", buildRequestsTab());

            add(tabs, BorderLayout.CENTER);
            refreshAll();
        }

        private JPanel buildUsersTab() {
            JPanel panel = Theme.createCardPanel(null);
            JPanel toolbar = new JPanel(new BorderLayout(8, 8));
            toolbar.setOpaque(false);

            JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
            left.setOpaque(false);
            JButton addBtn = Theme.createPrimaryButton("+ Add User");
            JButton editBtn = Theme.createWarningButton("Edit User");
            JButton delBtn = Theme.createDangerButton("Delete User");
            JButton refreshBtn = Theme.createSecondaryButton("Refresh");
            left.add(addBtn);
            left.add(editBtn);
            left.add(delBtn);
            left.add(refreshBtn);

            JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
            right.setOpaque(false);
            JButton searchBtn = Theme.createSecondaryButton("Search");
            right.add(new JLabel("Search:"));
            right.add(userSearchField);
            right.add(searchBtn);

            toolbar.add(left, BorderLayout.WEST);
            toolbar.add(right, BorderLayout.EAST);
            panel.add(toolbar, BorderLayout.NORTH);
            panel.add(new JScrollPane(usersTable), BorderLayout.CENTER);

            addBtn.addActionListener(e -> openUserDialog(null));
            editBtn.addActionListener(e -> {
                String id = getSelectedId(usersTable, usersModel);
                if (id == null) {
                    Theme.showWarning(this, "Select a user to edit.");
                    return;
                }
                openUserDialog(store.findUserById(id));
            });
            delBtn.addActionListener(e -> handleDeleteUser());
            searchBtn.addActionListener(e -> refreshUsers());
            userSearchField.addActionListener(e -> refreshUsers());
            refreshBtn.addActionListener(e -> {
                userSearchField.setText("");
                refreshUsers();
            });
            return panel;
        }

        private JPanel buildTypesTab() {
            JPanel panel = Theme.createCardPanel(null);
            JPanel toolbar = new JPanel(new BorderLayout(8, 8));
            toolbar.setOpaque(false);

            JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
            left.setOpaque(false);
            JButton addBtn = Theme.createPrimaryButton("+ Add Request Type");
            JButton editBtn = Theme.createWarningButton("Edit Type");
            JButton delBtn = Theme.createDangerButton("Delete Type");
            JButton refreshBtn = Theme.createSecondaryButton("Refresh");
            left.add(addBtn);
            left.add(editBtn);
            left.add(delBtn);
            left.add(refreshBtn);

            JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
            right.setOpaque(false);
            JButton searchBtn = Theme.createSecondaryButton("Search");
            right.add(new JLabel("Search:"));
            right.add(typeSearchField);
            right.add(searchBtn);

            toolbar.add(left, BorderLayout.WEST);
            toolbar.add(right, BorderLayout.EAST);
            panel.add(toolbar, BorderLayout.NORTH);
            panel.add(new JScrollPane(typesTable), BorderLayout.CENTER);

            addBtn.addActionListener(e -> openTypeDialog(null));
            editBtn.addActionListener(e -> {
                String id = getSelectedId(typesTable, typesModel);
                if (id == null) {
                    Theme.showWarning(this, "Select a request type to edit.");
                    return;
                }
                openTypeDialog(store.findRequestTypeById(id));
            });
            delBtn.addActionListener(e -> {
                String id = getSelectedId(typesTable, typesModel);
                if (id == null) {
                    Theme.showWarning(this, "Select a request type to delete.");
                    return;
                }
                if (!Theme.confirm(this, "Delete RequestType", "Delete RequestType " + id + "?")) return;
                try {
                    adminService.deleteRequestType(id);
                    Theme.saveStoreQuietly(store);
                    refreshAll();
                    Theme.showSuccess(this, "RequestType deleted.");
                } catch (RuntimeException ex) {
                    Theme.showError(this, ex.getMessage());
                }
            });
            searchBtn.addActionListener(e -> refreshTypes());
            typeSearchField.addActionListener(e -> refreshTypes());
            refreshBtn.addActionListener(e -> {
                typeSearchField.setText("");
                refreshTypes();
            });
            return panel;
        }

        private JPanel buildPhasesTab() {
            JPanel panel = Theme.createCardPanel(null);
            JPanel toolbar = new JPanel(new BorderLayout(8, 8));
            toolbar.setOpaque(false);

            JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
            left.setOpaque(false);
            JButton addBtn = Theme.createPrimaryButton("+ Add Phase");
            JButton editBtn = Theme.createWarningButton("Edit Phase");
            JButton toggleBtn = Theme.createSecondaryButton("Toggle isTerminal");
            JButton delBtn = Theme.createDangerButton("Delete Phase");
            left.add(addBtn);
            left.add(editBtn);
            left.add(toggleBtn);
            left.add(delBtn);

            JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
            right.setOpaque(false);
            JButton searchBtn = Theme.createSecondaryButton("Search");
            right.add(new JLabel("Search:"));
            right.add(phaseSearchField);
            right.add(searchBtn);

            toolbar.add(left, BorderLayout.WEST);
            toolbar.add(right, BorderLayout.EAST);
            panel.add(toolbar, BorderLayout.NORTH);
            panel.add(new JScrollPane(phasesTable), BorderLayout.CENTER);

            addBtn.addActionListener(e -> openPhaseDialog(null));
            editBtn.addActionListener(e -> {
                String id = getSelectedId(phasesTable, phasesModel);
                if (id == null) {
                    Theme.showWarning(this, "Select a phase to edit.");
                    return;
                }
                openPhaseDialog(adminService.getTaskPhaseOrThrow(id));
            });
            toggleBtn.addActionListener(e -> {
                String id = getSelectedId(phasesTable, phasesModel);
                if (id == null) {
                    Theme.showWarning(this, "Select a phase to toggle isTerminal.");
                    return;
                }
                try {
                    TaskPhase updated = adminService.toggleTaskPhaseTerminal(id);
                    Theme.saveStoreQuietly(store);
                    refreshAll();
                    Theme.showSuccess(this, "Phase '" + updated.getName() + "' terminal flag is now: " + updated.isTerminal());
                } catch (RuntimeException ex) {
                    Theme.showError(this, ex.getMessage());
                }
            });
            delBtn.addActionListener(e -> {
                String id = getSelectedId(phasesTable, phasesModel);
                if (id == null) {
                    Theme.showWarning(this, "Select a phase to delete.");
                    return;
                }
                if (!Theme.confirm(this, "Delete Phase", "Delete TaskPhase " + id + "?")) return;
                try {
                    adminService.deleteTaskPhase(id);
                    Theme.saveStoreQuietly(store);
                    refreshAll();
                    Theme.showSuccess(this, "TaskPhase deleted.");
                } catch (RuntimeException ex) {
                    Theme.showError(this, ex.getMessage());
                }
            });
            searchBtn.addActionListener(e -> refreshPhases());
            phaseSearchField.addActionListener(e -> refreshPhases());
            return panel;
        }

        private JPanel buildRequestsTab() {
            JPanel wrapper = new JPanel(new BorderLayout(10, 10));
            wrapper.setOpaque(false);

            JPanel topCard = Theme.createCardPanel(null);
            JButton refreshBtn = Theme.createSecondaryButton("Refresh Requests");
            refreshBtn.addActionListener(e -> refreshRequests());
            JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
            bar.setOpaque(false);
            bar.add(refreshBtn);
            topCard.add(bar, BorderLayout.NORTH);
            topCard.add(new JScrollPane(requestsTable), BorderLayout.CENTER);

            requestDetailContainer.setPreferredSize(new Dimension(100, 260));
            JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, topCard, requestDetailContainer);
            split.setResizeWeight(0.52);
            split.setDividerSize(8);
            split.setBorder(null);
            wrapper.add(split, BorderLayout.CENTER);

            requestsTable.getSelectionModel().addListSelectionListener(e -> {
                if (!e.getValueIsAdjusting()) {
                    updateRequestDetail();
                }
            });
            return wrapper;
        }

        private void refreshAll() {
            refreshUsers();
            refreshTypes();
            refreshPhases();
            refreshRequests();
        }

        private void refreshUsers() {
            usersModel.setRowCount(0);
            List<User> users = adminService.searchUsers(userSearchField.getText());
            for (User u : users) {
                String spec = (u instanceof Technician t) ? t.getSpecialty() : "-";
                usersModel.addRow(new Object[]{u.getId(), u.getName(), u.getRole(), u.getEmail(), spec});
            }
        }

        private void refreshTypes() {
            typesModel.setRowCount(0);
            for (RequestType rt : adminService.searchRequestTypes(typeSearchField.getText())) {
                typesModel.addRow(new Object[]{rt.getId(), rt.getName(), rt.getDescription()});
            }
        }

        private void refreshPhases() {
            phasesModel.setRowCount(0);
            for (TaskPhase tp : adminService.searchTaskPhases(phaseSearchField.getText())) {
                phasesModel.addRow(new Object[]{
                        tp.getId(),
                        tp.getName(),
                        tp.isTerminal() ? "Yes" : "No",
                        TaskPhase.isCorePhaseName(tp.getName()) ? "Core (Protected)" : "Custom"
                });
            }
        }

        private void refreshRequests() {
            requestsModel.setRowCount(0);
            for (MaintenanceRequest r : taskService.getAllRequests()) {
                requestsModel.addRow(new Object[]{
                        r.getRequestCode(),
                        r.getTitle(),
                        r.getRequestType() != null ? r.getRequestType().getName() : "-",
                        taskService.formatUserDisplay(r.getCreatedByUserId()),
                        taskService.formatUserDisplay(r.getAssignedTechnicianId()),
                        r.getCurrentPhase() != null ? r.getCurrentPhase().getName() : "UNKNOWN",
                        r.getCreationDate() != null ? r.getCreationDate().format(Theme.DATE_FORMAT) : "-"
                });
            }
            updateRequestDetail();
        }

        private void updateRequestDetail() {
            String code = getSelectedId(requestsTable, requestsModel);
            MaintenanceRequest req = code != null ? store.findRequestByCode(code) : null;
            requestDetailContainer.removeAll();
            JLabel hdr = new JLabel(req != null ? "Request Audit Trail — " + req.getRequestCode() : "Request Audit Trail");
            hdr.setFont(Theme.FONT_SECTION);
            requestDetailContainer.add(hdr, BorderLayout.NORTH);
            requestDetailContainer.add(Theme.createRequestTimelinePanel(store, req), BorderLayout.CENTER);
            requestDetailContainer.revalidate();
            requestDetailContainer.repaint();
        }

        private String getSelectedId(JTable table, DefaultTableModel model) {
            int viewRow = table.getSelectedRow();
            if (viewRow < 0) return null;
            int modelRow = table.convertRowIndexToModel(viewRow);
            Object val = model.getValueAt(modelRow, 0);
            return val != null ? val.toString() : null;
        }

        private void openUserDialog(User existing) {
            boolean editing = existing != null;
            JComboBox<String> roleBox = new JComboBox<>(new String[]{"EMPLOYEE", "SUPERVISOR", "TECHNICIAN", "ADMIN"});
            if (editing) {
                roleBox.setSelectedItem(existing.getRole());
                roleBox.setEnabled(false);
            }
            JTextField nameField = Theme.createTextField(18);
            JTextField emailField = Theme.createTextField(18);
            JTextField passField = Theme.createTextField(18);
            JTextField specField = Theme.createTextField(18);
            if (editing) {
                nameField.setText(existing.getName());
                emailField.setText(existing.getEmail());
                passField.setText(existing.getPassword());
                if (existing instanceof Technician t) {
                    specField.setText(t.getSpecialty());
                }
            }

            JPanel form = new JPanel(new GridLayout(0, 2, 8, 8));
            form.add(new JLabel("Role:"));
            form.add(roleBox);
            form.add(new JLabel("Name:"));
            form.add(nameField);
            form.add(new JLabel("Email:"));
            form.add(emailField);
            form.add(new JLabel("Password:"));
            form.add(passField);
            form.add(new JLabel("Specialty (Technicians):"));
            form.add(specField);

            int res = JOptionPane.showConfirmDialog(this, form,
                    editing ? "Edit User " + existing.getId() : "Create User",
                    JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
            if (res != JOptionPane.OK_OPTION) return;

            try {
                if (editing) {
                    adminService.updateUser(existing.getId(), nameField.getText(), emailField.getText(),
                            passField.getText(), specField.getText());
                    Theme.showSuccess(this, "User " + existing.getId() + " updated.");
                } else {
                    User created = adminService.createUser((String) roleBox.getSelectedItem(),
                            nameField.getText(), emailField.getText(), passField.getText(), specField.getText());
                    Theme.showSuccess(this, "Created user " + created.getId() + " (" + created.getRole() + ").");
                }
                Theme.saveStoreQuietly(store);
                refreshAll();
            } catch (RuntimeException ex) {
                Theme.showError(this, ex.getMessage());
            }
        }

        private void handleDeleteUser() {
            String id = getSelectedId(usersTable, usersModel);
            if (id == null) {
                Theme.showWarning(this, "Select a user to delete.");
                return;
            }
            if (!Theme.confirm(this, "Delete User", "Delete user " + id + "?")) return;
            try {
                adminService.deleteUser(id, currentUser.getId());
                Theme.saveStoreQuietly(store);
                refreshAll();
                Theme.showSuccess(this, "User " + id + " deleted.");
            } catch (RuntimeException ex) {
                Theme.showError(this, ex.getMessage());
            }
        }

        private void openTypeDialog(RequestType existing) {
            boolean editing = existing != null;
            JTextField nameField = Theme.createTextField(18);
            JTextField descField = Theme.createTextField(18);
            if (editing) {
                nameField.setText(existing.getName());
                descField.setText(existing.getDescription());
            }
            JPanel form = new JPanel(new GridLayout(0, 2, 8, 8));
            form.add(new JLabel("Name:"));
            form.add(nameField);
            form.add(new JLabel("Description:"));
            form.add(descField);

            int res = JOptionPane.showConfirmDialog(this, form,
                    editing ? "Edit RequestType " + existing.getId() : "Create RequestType",
                    JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
            if (res != JOptionPane.OK_OPTION) return;

            try {
                if (editing) {
                    adminService.updateRequestType(existing.getId(), nameField.getText(), descField.getText());
                    Theme.showSuccess(this, "RequestType updated.");
                } else {
                    RequestType created = adminService.createRequestType(nameField.getText(), descField.getText());
                    Theme.showSuccess(this, "Created RequestType " + created.getId() + ".");
                }
                Theme.saveStoreQuietly(store);
                refreshAll();
            } catch (RuntimeException ex) {
                Theme.showError(this, ex.getMessage());
            }
        }

        private void openPhaseDialog(TaskPhase existing) {
            boolean editing = existing != null;
            JTextField nameField = Theme.createTextField(18);
            JCheckBox terminalBox = new JCheckBox("Terminal Phase");
            if (editing) {
                nameField.setText(existing.getName());
                terminalBox.setSelected(existing.isTerminal());
            }
            JPanel form = new JPanel(new GridLayout(0, 2, 8, 8));
            form.add(new JLabel("Phase Name:"));
            form.add(nameField);
            form.add(new JLabel("Terminal:"));
            form.add(terminalBox);

            int res = JOptionPane.showConfirmDialog(this, form,
                    editing ? "Edit TaskPhase " + existing.getId() : "Create TaskPhase",
                    JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
            if (res != JOptionPane.OK_OPTION) return;

            try {
                if (editing) {
                    adminService.updateTaskPhase(existing.getId(), nameField.getText(), terminalBox.isSelected());
                    Theme.showSuccess(this, "TaskPhase updated.");
                } else {
                    TaskPhase created = adminService.createTaskPhase(nameField.getText(), terminalBox.isSelected());
                    Theme.showSuccess(this, "Created TaskPhase " + created.getId() + ".");
                }
                Theme.saveStoreQuietly(store);
                refreshAll();
            } catch (RuntimeException ex) {
                Theme.showError(this, ex.getMessage());
            }
        }
    }
}

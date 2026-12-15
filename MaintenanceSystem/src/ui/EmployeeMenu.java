package ui;

import models.Employee;
import models.MaintenanceRequest;
import models.RequestType;
import models.TaskPhase;
import services.DataSeeder;
import services.RequestService;
import store.DataStore;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.List;

/**
 * Swing GUI dashboard for Employees to submit maintenance requests,
 * edit or cancel their own requests before work starts, and track
 * StatusHistory timelines.
 */
public class EmployeeMenu {
    private final DataStore store;
    private final RequestService requestService;

    public EmployeeMenu(DataStore store) {
        this.store = store;
        this.requestService = new RequestService(store);
    }

    /**
     * Standalone preview launcher with seeded sample data.
     */
    public static void main(String[] args) {
        DataStore store = new DataStore();
        new DataSeeder().seed(store);
        Employee sara = (Employee) store.findUserById("U2");
        new EmployeeMenu(store).show(sara);
    }

    public void show(Employee currentUser) {
        show(currentUser, null);
    }

    public void show(Employee currentUser, Runnable onLogout) {
        if (currentUser == null) {
            return;
        }
        Theme.runOnEdt(() -> new EmployeeDashboardFrame(currentUser, onLogout).setVisible(true));
    }

    private class EmployeeDashboardFrame extends JFrame {
        private final Employee currentUser;
        private final DefaultTableModel tableModel;
        private final JTable requestsTable;
        private final JPanel statsPanel;
        private final JPanel timelineContainer;
        private final JTextField searchField;

        EmployeeDashboardFrame(Employee currentUser, Runnable onLogout) {
            super("Employee Portal — Maintenance & Service Request System");
            this.currentUser = currentUser;

            setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
            setSize(1080, 720);
            setMinimumSize(new Dimension(900, 600));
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

            JButton profileBtn = Theme.createHeaderButton("My Profile");
            JButton logoutBtn = Theme.createDangerButton("Logout");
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
                    "Employee Portal",
                    "Logged in as: " + currentUser.getName() + " (" + currentUser.getId() + ")",
                    profileBtn, logoutBtn
            ), BorderLayout.NORTH);

            JPanel body = new JPanel(new BorderLayout(12, 12));
            body.setBackground(Theme.BG_CANVAS);
            body.setBorder(new EmptyBorder(14, 16, 14, 16));

            statsPanel = new JPanel(new GridLayout(1, 4, 12, 0));
            statsPanel.setOpaque(false);
            body.add(statsPanel, BorderLayout.NORTH);

            JPanel tableCard = Theme.createCardPanel(null);
            JPanel toolbar = new JPanel(new BorderLayout(10, 8));
            toolbar.setOpaque(false);

            JPanel leftBtns = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
            leftBtns.setOpaque(false);
            JButton newBtn = Theme.createPrimaryButton("+ New Request");
            JButton editBtn = Theme.createWarningButton("Edit Request");
            JButton cancelBtn = Theme.createDangerButton("Cancel Request");
            JButton refreshBtn = Theme.createSecondaryButton("Refresh");
            leftBtns.add(newBtn);
            leftBtns.add(editBtn);
            leftBtns.add(cancelBtn);
            leftBtns.add(refreshBtn);

            JPanel rightSearch = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
            rightSearch.setOpaque(false);
            JLabel filterLbl = new JLabel("Search:");
            filterLbl.setFont(Theme.FONT_BOLD);
            searchField = Theme.createTextField(16);
            searchField.addActionListener(e -> refreshTable());
            JButton searchBtn = Theme.createSecondaryButton("Filter");
            searchBtn.addActionListener(e -> refreshTable());
            rightSearch.add(filterLbl);
            rightSearch.add(searchField);
            rightSearch.add(searchBtn);

            toolbar.add(leftBtns, BorderLayout.WEST);
            toolbar.add(rightSearch, BorderLayout.EAST);
            tableCard.add(toolbar, BorderLayout.NORTH);

            tableModel = Theme.createNonEditableTableModel(
                    "Code", "Title", "Type", "Location", "Phase", "Editable", "Assigned Tech", "Created"
            );
            requestsTable = Theme.createStyledTable(tableModel);
            Theme.applyPhaseColumnRenderer(requestsTable, 4);
            tableCard.add(new JScrollPane(requestsTable), BorderLayout.CENTER);

            timelineContainer = Theme.createCardPanel("Tracking & StatusHistory Timeline");
            timelineContainer.setPreferredSize(new Dimension(100, 260));

            JSplitPane splitPane = new JSplitPane(JSplitPane.VERTICAL_SPLIT, tableCard, timelineContainer);
            splitPane.setResizeWeight(0.54);
            splitPane.setDividerSize(8);
            splitPane.setBorder(null);
            body.add(splitPane, BorderLayout.CENTER);

            add(body, BorderLayout.CENTER);

            requestsTable.getSelectionModel().addListSelectionListener(e -> {
                if (!e.getValueIsAdjusting()) {
                    updateTimelinePanel();
                }
            });
            newBtn.addActionListener(e -> openCreateDialog());
            editBtn.addActionListener(e -> openEditDialog());
            cancelBtn.addActionListener(e -> handleCancelSelected());
            refreshBtn.addActionListener(e -> {
                searchField.setText("");
                refreshAll();
            });

            refreshAll();
        }

        private void refreshAll() {
            refreshStats();
            refreshTable();
        }

        private void refreshStats() {
            List<MaintenanceRequest> all = requestService.getRequestsByEmployee(currentUser.getId());
            int total = all.size();
            int editable = 0;
            int inProgress = 0;
            int terminal = 0;
            for (MaintenanceRequest r : all) {
                if (requestService.canEmployeeModifyOrCancel(r)) {
                    editable++;
                }
                TaskPhase p = r.getCurrentPhase();
                if (p != null && p.isTerminal()) {
                    terminal++;
                } else if (p != null && TaskPhase.IN_PROGRESS.equalsIgnoreCase(p.getName())) {
                    inProgress++;
                }
            }
            statsPanel.removeAll();
            statsPanel.add(Theme.createStatCard("My Submitted Requests", String.valueOf(total), Theme.SWING_PRIMARY));
            statsPanel.add(Theme.createStatCard("Editable (Pending / Assigned)", String.valueOf(editable), Theme.SWING_WARNING));
            statsPanel.add(Theme.createStatCard("In Progress (Locked)", String.valueOf(inProgress), Theme.SWING_ACCENT));
            statsPanel.add(Theme.createStatCard("Completed / Canceled", String.valueOf(terminal), Theme.SWING_SUCCESS));
            statsPanel.revalidate();
            statsPanel.repaint();
        }

        private void refreshTable() {
            String selectedCode = getSelectedRequestCode();
            String query = searchField.getText() == null ? "" : searchField.getText().trim().toLowerCase();

            tableModel.setRowCount(0);
            List<MaintenanceRequest> requests = requestService.getRequestsByEmployee(currentUser.getId());
            for (MaintenanceRequest r : requests) {
                String typeName = r.getRequestType() != null ? r.getRequestType().getName() : "-";
                String phaseName = r.getCurrentPhase() != null ? r.getCurrentPhase().getName() : "UNKNOWN";
                if (!query.isEmpty()) {
                    String blob = (r.getRequestCode() + " " + r.getTitle() + " " + r.getLocation()
                            + " " + typeName + " " + phaseName).toLowerCase();
                    if (!blob.contains(query)) {
                        continue;
                    }
                }
                boolean editable = requestService.canEmployeeModifyOrCancel(r);
                tableModel.addRow(new Object[]{
                        r.getRequestCode(),
                        r.getTitle(),
                        typeName,
                        r.getLocation(),
                        phaseName,
                        editable ? "Yes" : "No (Locked)",
                        requestService.formatUserDisplay(r.getAssignedTechnicianId()),
                        r.getCreationDate() != null ? r.getCreationDate().format(Theme.DATE_FORMAT) : "-"
                });
            }

            if (selectedCode != null) {
                selectRowByCode(selectedCode);
            } else if (tableModel.getRowCount() > 0) {
                requestsTable.setRowSelectionInterval(0, 0);
            }
            updateTimelinePanel();
        }

        private String getSelectedRequestCode() {
            int viewRow = requestsTable.getSelectedRow();
            if (viewRow < 0) return null;
            int modelRow = requestsTable.convertRowIndexToModel(viewRow);
            Object val = tableModel.getValueAt(modelRow, 0);
            return val != null ? val.toString() : null;
        }

        private void selectRowByCode(String code) {
            for (int r = 0; r < tableModel.getRowCount(); r++) {
                if (code.equalsIgnoreCase(String.valueOf(tableModel.getValueAt(r, 0)))) {
                    int viewRow = requestsTable.convertRowIndexToView(r);
                    if (viewRow >= 0) {
                        requestsTable.setRowSelectionInterval(viewRow, viewRow);
                    }
                    return;
                }
            }
        }

        private void updateTimelinePanel() {
            String code = getSelectedRequestCode();
            MaintenanceRequest req = null;
            if (code != null) {
                try {
                    req = requestService.getOwnedRequest(code, currentUser.getId());
                } catch (RuntimeException ignored) {
                    req = null;
                }
            }
            timelineContainer.removeAll();
            JLabel hdr = new JLabel(req != null
                    ? "Tracking & StatusHistory Timeline — " + req.getRequestCode()
                    : "Tracking & StatusHistory Timeline");
            hdr.setFont(Theme.FONT_SECTION);
            hdr.setForeground(Theme.TEXT_PRIMARY);
            timelineContainer.add(hdr, BorderLayout.NORTH);
            timelineContainer.add(Theme.createRequestTimelinePanel(store, req), BorderLayout.CENTER);
            timelineContainer.revalidate();
            timelineContainer.repaint();
        }

        private void openCreateDialog() {
            List<RequestType> types = requestService.getAvailableRequestTypes();
            if (types.isEmpty()) {
                Theme.showError(this, "No RequestTypes are configured in DataStore.");
                return;
            }

            JDialog dialog = new JDialog(this, "Create Maintenance Request", Dialog.ModalityType.APPLICATION_MODAL);
            dialog.setSize(490, 390);
            dialog.setResizable(false);
            dialog.setLocationRelativeTo(this);
            dialog.setLayout(new BorderLayout());
            dialog.add(Theme.createTopBar("New Maintenance Request",
                    "Auto-generates Request Code and starts in PENDING phase"), BorderLayout.NORTH);

            JPanel form = new JPanel(new GridBagLayout());
            form.setBackground(Theme.BG_SURFACE);
            form.setBorder(new EmptyBorder(16, 20, 10, 20));
            GridBagConstraints gbc = new GridBagConstraints();
            gbc.insets = new Insets(6, 6, 6, 6);
            gbc.fill = GridBagConstraints.HORIZONTAL;

            JComboBox<RequestType> typeCombo = new JComboBox<>(types.toArray(new RequestType[0]));
            JTextField titleField = Theme.createTextField(22);
            JTextField locationField = Theme.createTextField(22);
            JTextArea descArea = Theme.createTextArea(4, 22);

            addFormRow(form, gbc, 0, "Request Type:", typeCombo);
            addFormRow(form, gbc, 1, "Title:", titleField);
            addFormRow(form, gbc, 2, "Location:", locationField);
            addFormRow(form, gbc, 3, "Description:", new JScrollPane(descArea));
            dialog.add(form, BorderLayout.CENTER);

            JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 10));
            footer.setBackground(Theme.BG_CANVAS);
            JButton cancelBtn = Theme.createSecondaryButton("Cancel");
            JButton submitBtn = Theme.createPrimaryButton("Submit Request");
            cancelBtn.addActionListener(e -> dialog.dispose());
            submitBtn.addActionListener(e -> {
                RequestType selected = (RequestType) typeCombo.getSelectedItem();
                try {
                    MaintenanceRequest created = requestService.createRequest(
                            currentUser.getId(),
                            titleField.getText(),
                            descArea.getText(),
                            locationField.getText(),
                            selected != null ? selected.getId() : null
                    );
                    Theme.saveStoreQuietly(store);
                    dialog.dispose();
                    refreshAll();
                    selectRowByCode(created.getRequestCode());
                    Theme.showSuccess(this, "Request " + created.getRequestCode() + " created in PENDING phase.");
                } catch (RuntimeException ex) {
                    Theme.showError(dialog, ex.getMessage());
                }
            });
            footer.add(cancelBtn);
            footer.add(submitBtn);
            dialog.add(footer, BorderLayout.SOUTH);
            dialog.setVisible(true);
        }

        private void openEditDialog() {
            String code = getSelectedRequestCode();
            if (code == null) {
                Theme.showWarning(this, "Please select a request from the table first.");
                return;
            }
            MaintenanceRequest req;
            try {
                req = requestService.getModifiableRequest(code, currentUser.getId());
            } catch (RuntimeException ex) {
                Theme.showError(this, ex.getMessage());
                return;
            }

            List<RequestType> types = requestService.getAvailableRequestTypes();
            JDialog dialog = new JDialog(this, "Edit Request " + req.getRequestCode(), Dialog.ModalityType.APPLICATION_MODAL);
            dialog.setSize(490, 400);
            dialog.setResizable(false);
            dialog.setLocationRelativeTo(this);
            dialog.setLayout(new BorderLayout());
            dialog.add(Theme.createTopBar("Edit Request " + req.getRequestCode(),
                    "Current Phase: " + req.getCurrentPhase().getName() + " (Editable before IN_PROGRESS)"), BorderLayout.NORTH);

            JPanel form = new JPanel(new GridBagLayout());
            form.setBackground(Theme.BG_SURFACE);
            form.setBorder(new EmptyBorder(16, 20, 10, 20));
            GridBagConstraints gbc = new GridBagConstraints();
            gbc.insets = new Insets(6, 6, 6, 6);
            gbc.fill = GridBagConstraints.HORIZONTAL;

            JComboBox<RequestType> typeCombo = new JComboBox<>(types.toArray(new RequestType[0]));
            if (req.getRequestType() != null) {
                for (int i = 0; i < types.size(); i++) {
                    if (types.get(i).getId().equalsIgnoreCase(req.getRequestType().getId())) {
                        typeCombo.setSelectedIndex(i);
                        break;
                    }
                }
            }
            JTextField titleField = Theme.createTextField(22);
            titleField.setText(req.getTitle());
            JTextField locationField = Theme.createTextField(22);
            locationField.setText(req.getLocation());
            JTextArea descArea = Theme.createTextArea(4, 22);
            descArea.setText(req.getDescription());

            addFormRow(form, gbc, 0, "Request Type:", typeCombo);
            addFormRow(form, gbc, 1, "Title:", titleField);
            addFormRow(form, gbc, 2, "Location:", locationField);
            addFormRow(form, gbc, 3, "Description:", new JScrollPane(descArea));
            dialog.add(form, BorderLayout.CENTER);

            JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 10));
            footer.setBackground(Theme.BG_CANVAS);
            JButton cancelBtn = Theme.createSecondaryButton("Cancel");
            JButton saveBtn = Theme.createPrimaryButton("Save Changes");
            cancelBtn.addActionListener(e -> dialog.dispose());
            saveBtn.addActionListener(e -> {
                RequestType selected = (RequestType) typeCombo.getSelectedItem();
                try {
                    requestService.updateRequest(
                            req.getRequestCode(),
                            currentUser.getId(),
                            titleField.getText(),
                            descArea.getText(),
                            locationField.getText(),
                            selected != null ? selected.getId() : null
                    );
                    Theme.saveStoreQuietly(store);
                    dialog.dispose();
                    refreshAll();
                    selectRowByCode(req.getRequestCode());
                    Theme.showSuccess(this, "Request " + req.getRequestCode() + " updated.");
                } catch (RuntimeException ex) {
                    Theme.showError(dialog, ex.getMessage());
                }
            });
            footer.add(cancelBtn);
            footer.add(saveBtn);
            dialog.add(footer, BorderLayout.SOUTH);
            dialog.setVisible(true);
        }

        private void handleCancelSelected() {
            String code = getSelectedRequestCode();
            if (code == null) {
                Theme.showWarning(this, "Please select a request from the table first.");
                return;
            }
            try {
                MaintenanceRequest req = requestService.getModifiableRequest(code, currentUser.getId());
                boolean ok = Theme.confirm(this, "Cancel Request",
                        "Cancel request " + req.getRequestCode() + " (" + req.getTitle() + ")?\n"
                                + "This moves it to terminal phase CANCELED and cannot be undone.");
                if (!ok) {
                    return;
                }
                requestService.cancelRequest(req.getRequestCode(), currentUser.getId());
                Theme.saveStoreQuietly(store);
                refreshAll();
                selectRowByCode(req.getRequestCode());
                Theme.showSuccess(this, "Request " + req.getRequestCode() + " has been CANCELED.");
            } catch (RuntimeException ex) {
                Theme.showError(this, ex.getMessage());
            }
        }

        private void addFormRow(JPanel panel, GridBagConstraints gbc, int row, String label, JComponent comp) {
            gbc.gridx = 0;
            gbc.gridy = row;
            gbc.weightx = 0.28;
            gbc.anchor = GridBagConstraints.NORTHWEST;
            JLabel lbl = new JLabel(label);
            lbl.setFont(Theme.FONT_BOLD);
            lbl.setForeground(Theme.TEXT_PRIMARY);
            panel.add(lbl, gbc);

            gbc.gridx = 1;
            gbc.weightx = 0.72;
            panel.add(comp, gbc);
        }
    }
}

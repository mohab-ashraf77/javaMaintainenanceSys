package ui;

import models.MaintenanceRequest;
import models.Supervisor;
import models.TaskPhase;
import models.Technician;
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
 * Swing GUI dashboard for Supervisors to inspect maintenance requests,
 * assign/reassign technicians with specialty validation, view audit trails,
 * and open Supervisor reports.
 */
public class SupervisorMenu {
    private final DataStore store;
    private final TaskService taskService;

    public SupervisorMenu(DataStore store) {
        this.store = store;
        this.taskService = new TaskService(store);
    }

    public void show(Supervisor currentUser) {
        show(currentUser, null);
    }

    public void show(Supervisor currentUser, Runnable onLogout) {
        if (currentUser == null) {
            return;
        }
        Theme.runOnEdt(() -> new SupervisorDashboardFrame(currentUser, onLogout).setVisible(true));
    }

    private class SupervisorDashboardFrame extends JFrame {
        private final Supervisor currentUser;
        private final JComboBox<String> filterBox;
        private final DefaultTableModel tableModel;
        private final JTable requestsTable;
        private final JPanel statsPanel;
        private final JPanel timelineContainer;

        SupervisorDashboardFrame(Supervisor currentUser, Runnable onLogout) {
            super("Supervisor Dashboard — Maintenance & Service Request System");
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

            JButton reportsBtn = Theme.createHeaderButton("Supervisor Reports");
            JButton profileBtn = Theme.createHeaderButton("My Profile");
            JButton logoutBtn = Theme.createDangerButton("Logout");
            reportsBtn.addActionListener(e -> new ReportMenu(store).showSupervisorReports(this));
            profileBtn.addActionListener(e -> new ProfileMenu(store).show(this, currentUser));
            logoutBtn.addActionListener(e -> {
                Theme.saveStoreQuietly(store);
                dispose();
                if (onLogout != null) {
                    onLogout.run();
                }
            });

            add(Theme.createTopBar(
                    "Supervisor Dashboard",
                    "Logged in as: " + currentUser.getName() + " (" + currentUser.getId() + ")",
                    reportsBtn, profileBtn, logoutBtn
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

            JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
            actions.setOpaque(false);
            JButton assignBtn = Theme.createPrimaryButton("Assign Technician");
            JButton reassignBtn = Theme.createWarningButton("Reassign Technician");
            JButton refreshBtn = Theme.createSecondaryButton("Refresh");
            actions.add(assignBtn);
            actions.add(reassignBtn);
            actions.add(refreshBtn);

            JPanel filterPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
            filterPanel.setOpaque(false);
            JLabel filterLbl = new JLabel("View:");
            filterLbl.setFont(Theme.FONT_BOLD);
            filterBox = new JComboBox<>(new String[]{
                    "All Requests",
                    "Unassigned (Pending)",
                    "Reassignable (Active Assigned)"
            });
            filterBox.addActionListener(e -> refreshTable());
            filterPanel.add(filterLbl);
            filterPanel.add(filterBox);

            toolbar.add(actions, BorderLayout.WEST);
            toolbar.add(filterPanel, BorderLayout.EAST);
            tableCard.add(toolbar, BorderLayout.NORTH);

            tableModel = Theme.createNonEditableTableModel(
                    "Code", "Title", "Type", "Location", "Phase", "Employee", "Technician", "Hours", "Created"
            );
            requestsTable = Theme.createStyledTable(tableModel);
            Theme.applyPhaseColumnRenderer(requestsTable, 4);
            tableCard.add(new JScrollPane(requestsTable), BorderLayout.CENTER);

            timelineContainer = Theme.createCardPanel("Audit Trail & Work Logs");
            timelineContainer.setPreferredSize(new Dimension(100, 260));

            JSplitPane splitPane = new JSplitPane(JSplitPane.VERTICAL_SPLIT, tableCard, timelineContainer);
            splitPane.setResizeWeight(0.55);
            splitPane.setDividerSize(8);
            splitPane.setBorder(null);
            body.add(splitPane, BorderLayout.CENTER);

            add(body, BorderLayout.CENTER);

            requestsTable.getSelectionModel().addListSelectionListener(e -> {
                if (!e.getValueIsAdjusting()) {
                    updateTimelinePanel();
                }
            });
            assignBtn.addActionListener(e -> handleAssign());
            reassignBtn.addActionListener(e -> handleReassign());
            refreshBtn.addActionListener(e -> refreshAll());

            refreshAll();
        }

        private void refreshAll() {
            refreshStats();
            refreshTable();
        }

        private void refreshStats() {
            List<MaintenanceRequest> all = taskService.getAllRequests();
            int unassigned = taskService.getUnassignedRequests().size();
            int activeAssigned = taskService.getReassignableRequests().size();
            int completed = 0;
            for (MaintenanceRequest r : all) {
                if (r.getCurrentPhase() != null && TaskPhase.COMPLETED.equalsIgnoreCase(r.getCurrentPhase().getName())) {
                    completed++;
                }
            }
            statsPanel.removeAll();
            statsPanel.add(Theme.createStatCard("Total Requests", String.valueOf(all.size()), Theme.SWING_PRIMARY));
            statsPanel.add(Theme.createStatCard("Unassigned (Pending)", String.valueOf(unassigned), Theme.SWING_WARNING));
            statsPanel.add(Theme.createStatCard("Active Assigned", String.valueOf(activeAssigned), Theme.SWING_ACCENT));
            statsPanel.add(Theme.createStatCard("Completed", String.valueOf(completed), Theme.SWING_SUCCESS));
            statsPanel.revalidate();
            statsPanel.repaint();
        }

        private void refreshTable() {
            String selectedCode = getSelectedCode();
            tableModel.setRowCount(0);

            int mode = filterBox.getSelectedIndex();
            List<MaintenanceRequest> list = switch (mode) {
                case 1 -> taskService.getUnassignedRequests();
                case 2 -> taskService.getReassignableRequests();
                default -> taskService.getAllRequests();
            };

            for (MaintenanceRequest r : list) {
                tableModel.addRow(new Object[]{
                        r.getRequestCode(),
                        r.getTitle(),
                        r.getRequestType() != null ? r.getRequestType().getName() : "-",
                        r.getLocation(),
                        r.getCurrentPhase() != null ? r.getCurrentPhase().getName() : "UNKNOWN",
                        taskService.formatUserDisplay(r.getCreatedByUserId()),
                        taskService.formatUserDisplay(r.getAssignedTechnicianId()),
                        String.format("%.2f", r.getTotalHoursSpent()),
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

        private String getSelectedCode() {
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
            String code = getSelectedCode();
            MaintenanceRequest req = null;
            if (code != null) {
                try {
                    req = taskService.getRequestOrThrow(code);
                } catch (RuntimeException ignored) {
                    req = null;
                }
            }
            timelineContainer.removeAll();
            JLabel hdr = new JLabel(req != null
                    ? "Audit Trail & Work Logs — " + req.getRequestCode()
                    : "Audit Trail & Work Logs");
            hdr.setFont(Theme.FONT_SECTION);
            hdr.setForeground(Theme.TEXT_PRIMARY);
            timelineContainer.add(hdr, BorderLayout.NORTH);
            timelineContainer.add(Theme.createRequestTimelinePanel(store, req), BorderLayout.CENTER);
            timelineContainer.revalidate();
            timelineContainer.repaint();
        }

        private void handleAssign() {
            String code = getSelectedCode();
            if (code == null) {
                Theme.showWarning(this, "Please select an unassigned PENDING request first.");
                return;
            }
            try {
                MaintenanceRequest req = taskService.getRequestOrThrow(code);
                Technician tech = pickTechnicianDialog("Assign Technician to " + req.getRequestCode(), req);
                if (tech == null) return;

                taskService.assignTask(req.getRequestCode(), tech.getId(), currentUser.getId());
                Theme.saveStoreQuietly(store);
                refreshAll();
                selectRowByCode(req.getRequestCode());
                Theme.showSuccess(this, "Assigned " + req.getRequestCode() + " to "
                        + taskService.formatUserDisplay(tech.getId()) + " (Phase -> ASSIGNED).");
            } catch (RuntimeException ex) {
                Theme.showError(this, ex.getMessage());
            }
        }

        private void handleReassign() {
            String code = getSelectedCode();
            if (code == null) {
                Theme.showWarning(this, "Please select an active assigned request first.");
                return;
            }
            try {
                MaintenanceRequest req = taskService.getRequestOrThrow(code);
                Technician tech = pickTechnicianDialog("Reassign Technician for " + req.getRequestCode(), req);
                if (tech == null) return;

                if (!Theme.confirm(this, "Confirm Reassignment",
                        "Reassign " + req.getRequestCode() + " to " + tech.getName()
                                + " (" + tech.getId() + ")?\nPrior WorkLogs (" + req.getWorkLogs().size() + ") will be preserved.")) {
                    return;
                }
                taskService.reassignTask(req.getRequestCode(), tech.getId(), currentUser.getId());
                Theme.saveStoreQuietly(store);
                refreshAll();
                selectRowByCode(req.getRequestCode());
                Theme.showSuccess(this, "Reassigned " + req.getRequestCode() + " to "
                        + taskService.formatUserDisplay(tech.getId()) + ".");
            } catch (RuntimeException ex) {
                Theme.showError(this, ex.getMessage());
            }
        }

        private Technician pickTechnicianDialog(String title, MaintenanceRequest req) {
            List<Technician> matching = taskService.getMatchingTechnicians(req.getRequestType());
            List<Technician> choices = matching.isEmpty() ? taskService.getAllTechnicians() : matching;
            if (choices.isEmpty()) {
                Theme.showError(this, "No technicians available in the system.");
                return null;
            }

            String[] labels = new String[choices.size()];
            for (int i = 0; i < choices.size(); i++) {
                Technician t = choices.get(i);
                labels[i] = String.format("%s - %s [%s] (Active: %d)",
                        t.getId(), t.getName(), t.getSpecialty(),
                        taskService.getActiveTaskCountForTechnician(t.getId()));
            }

            Object picked = JOptionPane.showInputDialog(
                    this,
                    "Request Type: " + (req.getRequestType() != null ? req.getRequestType().getName() : "-")
                            + "\nSelect Technician:",
                    title,
                    JOptionPane.PLAIN_MESSAGE,
                    null,
                    labels,
                    labels[0]
            );
            if (picked == null) return null;
            for (int i = 0; i < labels.length; i++) {
                if (labels[i].equals(picked)) {
                    return choices.get(i);
                }
            }
            return null;
        }
    }
}

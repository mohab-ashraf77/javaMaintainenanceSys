package ui;

import models.MaintenanceRequest;
import models.TaskPhase;
import models.Technician;
import models.WorkLog;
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
 * Swing GUI dashboard for Technicians to view tasks assigned to their ID,
 * transition tasks through ASSIGNED -> IN_PROGRESS -> COMPLETED,
 * log work hours and descriptions, and inspect full audit trails.
 */
public class TechnicianMenu {
    private final DataStore store;
    private final TaskService taskService;

    public TechnicianMenu(DataStore store) {
        this.store = store;
        this.taskService = new TaskService(store);
    }

    public void show(Technician currentUser) {
        show(currentUser, null);
    }

    public void show(Technician currentUser, Runnable onLogout) {
        if (currentUser == null) {
            return;
        }
        Theme.runOnEdt(() -> new TechnicianDashboardFrame(currentUser, onLogout).setVisible(true));
    }

    private class TechnicianDashboardFrame extends JFrame {
        private final Technician currentUser;
        private final DefaultTableModel tableModel;
        private final JTable tasksTable;
        private final JPanel statsPanel;
        private final JPanel timelineContainer;

        TechnicianDashboardFrame(Technician currentUser, Runnable onLogout) {
            super("Technician Dashboard — Maintenance & Service Request System");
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
            profileBtn.addActionListener(e -> new ProfileMenu(store).show(this, currentUser));
            logoutBtn.addActionListener(e -> {
                Theme.saveStoreQuietly(store);
                dispose();
                if (onLogout != null) {
                    onLogout.run();
                }
            });

            add(Theme.createTopBar(
                    "Technician Dashboard (" + currentUser.getSpecialty() + ")",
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
            JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
            toolbar.setOpaque(false);
            JButton startBtn = Theme.createPrimaryButton("Start Task (IN_PROGRESS)");
            JButton logBtn = Theme.createWarningButton("Log Work Hours");
            JButton completeBtn = Theme.createSuccessButton("Complete Task");
            JButton refreshBtn = Theme.createSecondaryButton("Refresh");
            toolbar.add(startBtn);
            toolbar.add(logBtn);
            toolbar.add(completeBtn);
            toolbar.add(refreshBtn);
            tableCard.add(toolbar, BorderLayout.NORTH);

            tableModel = Theme.createNonEditableTableModel(
                    "Code", "Title", "Type", "Location", "Phase", "Employee", "Hours Logged", "Created"
            );
            tasksTable = Theme.createStyledTable(tableModel);
            Theme.applyPhaseColumnRenderer(tasksTable, 4);
            tableCard.add(new JScrollPane(tasksTable), BorderLayout.CENTER);

            timelineContainer = Theme.createCardPanel("Task Audit Trail & Work Logs");
            timelineContainer.setPreferredSize(new Dimension(100, 260));

            JSplitPane splitPane = new JSplitPane(JSplitPane.VERTICAL_SPLIT, tableCard, timelineContainer);
            splitPane.setResizeWeight(0.55);
            splitPane.setDividerSize(8);
            splitPane.setBorder(null);
            body.add(splitPane, BorderLayout.CENTER);

            add(body, BorderLayout.CENTER);

            tasksTable.getSelectionModel().addListSelectionListener(e -> {
                if (!e.getValueIsAdjusting()) {
                    updateTimelinePanel();
                }
            });
            startBtn.addActionListener(e -> handleStartTask());
            logBtn.addActionListener(e -> handleLogWork());
            completeBtn.addActionListener(e -> handleCompleteTask());
            refreshBtn.addActionListener(e -> refreshAll());

            refreshAll();
        }

        private void refreshAll() {
            refreshStats();
            refreshTable();
        }

        private void refreshStats() {
            List<MaintenanceRequest> all = taskService.getTasksForTechnician(currentUser.getId());
            int assigned = taskService.getTasksForTechnicianInPhase(currentUser.getId(), TaskPhase.ASSIGNED).size();
            int inProg = taskService.getTasksForTechnicianInPhase(currentUser.getId(), TaskPhase.IN_PROGRESS).size();
            int completed = taskService.getTasksForTechnicianInPhase(currentUser.getId(), TaskPhase.COMPLETED).size();

            statsPanel.removeAll();
            statsPanel.add(Theme.createStatCard("Total Assigned", String.valueOf(all.size()), Theme.SWING_PRIMARY));
            statsPanel.add(Theme.createStatCard("Ready to Start", String.valueOf(assigned), Theme.SWING_WARNING));
            statsPanel.add(Theme.createStatCard("In Progress", String.valueOf(inProg), Theme.SWING_ACCENT));
            statsPanel.add(Theme.createStatCard("Completed", String.valueOf(completed), Theme.SWING_SUCCESS));
            statsPanel.revalidate();
            statsPanel.repaint();
        }

        private void refreshTable() {
            String selectedCode = getSelectedCode();
            tableModel.setRowCount(0);

            for (MaintenanceRequest r : taskService.getTasksForTechnician(currentUser.getId())) {
                tableModel.addRow(new Object[]{
                        r.getRequestCode(),
                        r.getTitle(),
                        r.getRequestType() != null ? r.getRequestType().getName() : "-",
                        r.getLocation(),
                        r.getCurrentPhase() != null ? r.getCurrentPhase().getName() : "UNKNOWN",
                        taskService.formatUserDisplay(r.getCreatedByUserId()),
                        String.format("%.2f hrs", r.getTotalHoursSpent()),
                        r.getCreationDate() != null ? r.getCreationDate().format(Theme.DATE_FORMAT) : "-"
                });
            }

            if (selectedCode != null) {
                selectRowByCode(selectedCode);
            } else if (tableModel.getRowCount() > 0) {
                tasksTable.setRowSelectionInterval(0, 0);
            }
            updateTimelinePanel();
        }

        private String getSelectedCode() {
            int viewRow = tasksTable.getSelectedRow();
            if (viewRow < 0) return null;
            int modelRow = tasksTable.convertRowIndexToModel(viewRow);
            Object val = tableModel.getValueAt(modelRow, 0);
            return val != null ? val.toString() : null;
        }

        private void selectRowByCode(String code) {
            for (int r = 0; r < tableModel.getRowCount(); r++) {
                if (code.equalsIgnoreCase(String.valueOf(tableModel.getValueAt(r, 0)))) {
                    int viewRow = tasksTable.convertRowIndexToView(r);
                    if (viewRow >= 0) {
                        tasksTable.setRowSelectionInterval(viewRow, viewRow);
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
                    req = taskService.getTaskForTechnician(code, currentUser.getId());
                } catch (RuntimeException ignored) {
                    req = null;
                }
            }
            timelineContainer.removeAll();
            JLabel hdr = new JLabel(req != null
                    ? "Task Audit Trail & Work Logs — " + req.getRequestCode()
                    : "Task Audit Trail & Work Logs");
            hdr.setFont(Theme.FONT_SECTION);
            hdr.setForeground(Theme.TEXT_PRIMARY);
            timelineContainer.add(hdr, BorderLayout.NORTH);
            timelineContainer.add(Theme.createRequestTimelinePanel(store, req), BorderLayout.CENTER);
            timelineContainer.revalidate();
            timelineContainer.repaint();
        }

        private void handleStartTask() {
            String code = getSelectedCode();
            if (code == null) {
                Theme.showWarning(this, "Please select an ASSIGNED task first.");
                return;
            }
            try {
                taskService.startTask(code, currentUser.getId());
                Theme.saveStoreQuietly(store);
                refreshAll();
                selectRowByCode(code);
                Theme.showSuccess(this, "Task " + code + " moved to IN_PROGRESS.");
            } catch (RuntimeException ex) {
                Theme.showError(this, ex.getMessage());
            }
        }

        private void handleLogWork() {
            String code = getSelectedCode();
            if (code == null) {
                Theme.showWarning(this, "Please select an IN_PROGRESS task first.");
                return;
            }
            try {
                MaintenanceRequest req = taskService.validateCanLogWork(code, currentUser.getId());

                JPanel panel = new JPanel(new GridLayout(0, 1, 6, 6));
                JTextField hoursField = Theme.createTextField(12);
                JTextArea descArea = Theme.createTextArea(3, 24);
                panel.add(new JLabel("Hours Spent (e.g. 1.5):"));
                panel.add(hoursField);
                panel.add(new JLabel("Work Description:"));
                panel.add(new JScrollPane(descArea));

                int res = JOptionPane.showConfirmDialog(this, panel,
                        "Log Work on " + req.getRequestCode(), JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
                if (res != JOptionPane.OK_OPTION) {
                    return;
                }
                double hours = Double.parseDouble(hoursField.getText().trim());
                WorkLog entry = taskService.logWork(req.getRequestCode(), currentUser.getId(), hours, descArea.getText());
                Theme.saveStoreQuietly(store);
                refreshAll();
                selectRowByCode(req.getRequestCode());
                Theme.showSuccess(this, String.format("Logged %.2f hrs on %s.", entry.getHoursSpent(), req.getRequestCode()));
            } catch (NumberFormatException ex) {
                Theme.showError(this, "Please enter a valid numeric value for hours.");
            } catch (RuntimeException ex) {
                Theme.showError(this, ex.getMessage());
            }
        }

        private void handleCompleteTask() {
            String code = getSelectedCode();
            if (code == null) {
                Theme.showWarning(this, "Please select an IN_PROGRESS task first.");
                return;
            }
            try {
                MaintenanceRequest req = taskService.getTaskForTechnician(code, currentUser.getId());
                if (!TaskPhase.IN_PROGRESS.equalsIgnoreCase(req.getCurrentPhase().getName())) {
                    taskService.completeTask(req.getRequestCode(), currentUser.getId());
                    return;
                }
                String extra = req.getWorkLogs().isEmpty()
                        ? "\nWarning: No work logs have been recorded yet."
                        : "\nTotal Work Logs: " + req.getWorkLogs().size()
                          + " (" + String.format("%.2f hrs", req.getTotalHoursSpent()) + ")";
                if (!Theme.confirm(this, "Complete Task",
                        "Mark " + req.getRequestCode() + " as COMPLETED? (Terminal phase cannot be reopened)" + extra)) {
                    return;
                }
                taskService.completeTask(req.getRequestCode(), currentUser.getId());
                Theme.saveStoreQuietly(store);
                refreshAll();
                selectRowByCode(req.getRequestCode());
                Theme.showSuccess(this, "Task " + req.getRequestCode() + " marked COMPLETED.");
            } catch (RuntimeException ex) {
                Theme.showError(this, ex.getMessage());
            }
        }
    }
}

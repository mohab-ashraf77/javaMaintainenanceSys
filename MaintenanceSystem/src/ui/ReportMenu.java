package ui;

import models.RequestType;
import models.TaskPhase;
import services.ReportService;
import store.DataStore;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;

/**
 * Swing report viewer for Admin and Supervisor reports.
 */
public class ReportMenu {
    private final DataStore store;
    private final ReportService reportService;

    public ReportMenu(DataStore store) {
        this.store = store;
        this.reportService = new ReportService(store);
    }

    public void showAdminReports() {
        showAdminReports(null);
    }

    public void showAdminReports(Component parent) {
        Theme.runOnEdt(() -> openReportsDialog(parent, "Admin Reports", true));
    }

    public void showSupervisorReports() {
        showSupervisorReports(null);
    }

    public void showSupervisorReports(Component parent) {
        Theme.runOnEdt(() -> openReportsDialog(parent, "Supervisor Reports", false));
    }

    private void openReportsDialog(Component parent, String title, boolean isAdmin) {
        Window owner = parent != null ? SwingUtilities.getWindowAncestor(parent) : null;
        JDialog dialog = new JDialog(owner, title, Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setSize(960, 580);
        dialog.setLocationRelativeTo(parent);
        dialog.setLayout(new BorderLayout());

        dialog.add(Theme.createTopBar(title, "Live summary reports generated from DataStore"), BorderLayout.NORTH);

        JTabbedPane tabs = new JTabbedPane();
        tabs.setBorder(new EmptyBorder(12, 14, 12, 14));

        if (isAdmin) {
            tabs.addTab("Request Report", buildFilteredRequestReportPanel(dialog));
        } else {
            tabs.addTab("Technician Workload Report", buildTablePanel(
                    new String[]{"Tech ID", "Name", "Specialty", "Pending (Assigned)", "In Progress", "Completed", "Total Assigned", "Logged Hours"},
                    reportService.getTechnicianWorkloadReport(),
                    -1
            ));
        }

        tabs.addTab("Completion Time Report", buildTablePanel(
                new String[]{"Request Code", "Title", "Technician", "Work Hours", "Turnaround", "Creation Date"},
                reportService.getCompletionTimeReport(),
                -1
        ));

        dialog.add(tabs, BorderLayout.CENTER);

        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 12, 10));
        footer.setBackground(Theme.BG_CANVAS);
        JButton closeBtn = Theme.createSecondaryButton("Close");
        closeBtn.addActionListener(e -> dialog.dispose());
        footer.add(closeBtn);
        dialog.add(footer, BorderLayout.SOUTH);

        dialog.setVisible(true);
    }

    private JPanel buildFilteredRequestReportPanel(JDialog parentDialog) {
        JPanel root = new JPanel(new BorderLayout(10, 10));
        root.setBackground(Theme.BG_SURFACE);
        root.setBorder(new EmptyBorder(8, 8, 8, 8));

        JPanel filterBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 6));
        filterBar.setBackground(Theme.BG_ROW_ALT);

        JTextField fromField = Theme.createTextField(9);
        fromField.setToolTipText("yyyy-MM-dd");
        JTextField toField = Theme.createTextField(9);
        toField.setToolTipText("yyyy-MM-dd");

        JComboBox<FilterOption> typeCombo = new JComboBox<>();
        typeCombo.addItem(new FilterOption(null, "All"));
        for (RequestType rt : store.getRequestTypes()) {
            typeCombo.addItem(new FilterOption(rt.getId(), rt.getName()));
        }

        JComboBox<FilterOption> statusCombo = new JComboBox<>();
        statusCombo.addItem(new FilterOption(null, "All"));
        for (TaskPhase tp : store.getTaskPhases()) {
            statusCombo.addItem(new FilterOption(tp.getName(), tp.getName()));
        }

        JButton generateBtn = Theme.createPrimaryButton("Generate");
        JButton resetBtn = Theme.createSecondaryButton("Reset");
        JLabel countLabel = new JLabel();
        countLabel.setFont(Theme.FONT_SMALL);
        countLabel.setForeground(Theme.TEXT_SECONDARY);

        filterBar.add(new JLabel("From (yyyy-MM-dd):"));
        filterBar.add(fromField);
        filterBar.add(new JLabel("To (yyyy-MM-dd):"));
        filterBar.add(toField);
        filterBar.add(new JLabel("Type:"));
        filterBar.add(typeCombo);
        filterBar.add(new JLabel("Status:"));
        filterBar.add(statusCombo);
        filterBar.add(generateBtn);
        filterBar.add(resetBtn);
        filterBar.add(countLabel);

        String[] headers = {"Request Code", "Title", "Type", "Employee", "Technician", "Status", "Creation Date"};
        DefaultTableModel model = Theme.createNonEditableTableModel(headers);
        JTable table = Theme.createStyledTable(model);
        Theme.applyPhaseColumnRenderer(table, 5);

        Runnable applyFilters = () -> {
            LocalDate fromDate;
            LocalDate toDate;
            try {
                fromDate = parseOptionalDate(fromField.getText(), "From");
                toDate = parseOptionalDate(toField.getText(), "To");
            } catch (IllegalArgumentException ex) {
                Theme.showError(parentDialog, ex.getMessage());
                return;
            }
            if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
                Theme.showError(parentDialog, "'From' date (" + fromDate + ") cannot be after 'To' date (" + toDate + ").");
                return;
            }

            FilterOption selectedType = (FilterOption) typeCombo.getSelectedItem();
            FilterOption selectedStatus = (FilterOption) statusCombo.getSelectedItem();
            String typeId = selectedType != null ? selectedType.value : null;
            String phaseName = selectedStatus != null ? selectedStatus.value : null;

            List<String[]> rows = reportService.getRequestReport(fromDate, toDate, typeId, phaseName);
            model.setRowCount(0);
            for (String[] row : rows) {
                model.addRow(row);
            }
            countLabel.setText(rows.size() == 1 ? "1 request found" : rows.size() + " requests found");
        };

        generateBtn.addActionListener(e -> applyFilters.run());
        fromField.addActionListener(e -> applyFilters.run());
        toField.addActionListener(e -> applyFilters.run());
        resetBtn.addActionListener(e -> {
            fromField.setText("");
            toField.setText("");
            typeCombo.setSelectedIndex(0);
            statusCombo.setSelectedIndex(0);
            applyFilters.run();
        });

        applyFilters.run();

        root.add(filterBar, BorderLayout.NORTH);
        root.add(new JScrollPane(table), BorderLayout.CENTER);
        return root;
    }

    private LocalDate parseOptionalDate(String raw, String fieldLabel) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(raw.trim(), Theme.DATE_FORMAT);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Invalid " + fieldLabel + " date '" + raw.trim()
                    + "'. Expected format: yyyy-MM-dd (e.g. 2026-12-12).");
        }
    }

    private JPanel buildTablePanel(String[] headers, List<String[]> rows, int phaseCol) {
        DefaultTableModel model = Theme.createNonEditableTableModel(headers);
        for (String[] row : rows) {
            model.addRow(row);
        }
        JTable table = Theme.createStyledTable(model);
        if (phaseCol >= 0) {
            Theme.applyPhaseColumnRenderer(table, phaseCol);
        }
        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.setBackground(Theme.BG_SURFACE);
        wrapper.add(new JScrollPane(table), BorderLayout.CENTER);
        return wrapper;
    }

    private record FilterOption(String value, String label) {
        @Override
        public String toString() {
            return label;
        }
    }
}

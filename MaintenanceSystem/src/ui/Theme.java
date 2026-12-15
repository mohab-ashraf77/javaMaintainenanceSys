package ui;

import models.MaintenanceRequest;
import models.StatusHistory;
import models.TaskPhase;
import models.User;
import models.WorkLog;
import services.FileStorageService;
import store.DataStore;

import javax.swing.*;
import javax.swing.border.Border;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;
import java.awt.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Scanner;

/**
 * Unified console UI theme, layout helpers, and safe input utilities
 * shared across all menus in the Maintenance & Service Request Management System.
 */
public final class Theme {

    // ---- Layout Constants ----
    public static final int WIDTH = 74;
    public static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    public static final DateTimeFormatter DATE_TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    // ---- ANSI Color Toggle (set false if your IDE console prints raw escape codes) ----
    private static boolean colorsEnabled = true;

    private static final String ANSI_RESET   = "\u001B[0m";
    private static final String ANSI_BOLD    = "\u001B[1m";
    private static final String ANSI_DIM     = "\u001B[2m";
    private static final String ANSI_RED     = "\u001B[31m";
    private static final String ANSI_GREEN   = "\u001B[32m";
    private static final String ANSI_YELLOW  = "\u001B[33m";
    private static final String ANSI_BLUE    = "\u001B[34m";
    private static final String ANSI_MAGENTA = "\u001B[35m";
    private static final String ANSI_CYAN    = "\u001B[36m";
    private static final String ANSI_WHITE   = "\u001B[37m";

    // Single shared Scanner over System.in to prevent stream/newline bugs across menus
    private static final Scanner SCANNER = new Scanner(System.in);

    private Theme() {
        // Utility class
    }

    public static boolean isColorsEnabled() {
        return colorsEnabled;
    }

    public static void setColorsEnabled(boolean enabled) {
        colorsEnabled = enabled;
    }

    // ---- Color Helpers ----
    private static String style(String ansi, String text) {
        if (!colorsEnabled) {
            return text;
        }
        return ansi + text + ANSI_RESET;
    }

    public static String primary(String text) { return style(ANSI_BOLD + ANSI_CYAN, text); }
    public static String accent(String text)  { return style(ANSI_BLUE, text); }
    public static String success(String text) { return style(ANSI_GREEN, text); }
    public static String warning(String text) { return style(ANSI_YELLOW, text); }
    public static String error(String text)   { return style(ANSI_RED, text); }
    public static String muted(String text)   { return style(ANSI_DIM + ANSI_WHITE, text); }
    public static String bold(String text)    { return style(ANSI_BOLD, text); }

    // ---- Banners, Headers & Dividers ----
    public static void printAppBanner() {
        System.out.println();
        System.out.println(primary("=".repeat(WIDTH)));
        System.out.println(primary(centerText("MAINTENANCE & SERVICE REQUEST MANAGEMENT SYSTEM", WIDTH)));
        System.out.println(muted(centerText("Unified Console Portal", WIDTH)));
        System.out.println(primary("=".repeat(WIDTH)));
    }

    public static void printHeader(String title) {
        System.out.println();
        System.out.println(primary("=".repeat(WIDTH)));
        System.out.println(primary("  " + title.toUpperCase()));
        System.out.println(primary("=".repeat(WIDTH)));
    }

    public static void printRoleBanner(User user) {
        if (user == null) return;
        System.out.println();
        System.out.println(primary("=".repeat(WIDTH)));
        String header = String.format("  %s DASHBOARD  |  User: %s (%s)",
                user.getRole(), user.getName(), user.getId());
        System.out.println(primary(header));
        System.out.println(primary("=".repeat(WIDTH)));
    }

    public static void printSection(String title) {
        System.out.println();
        System.out.println(bold("--- " + title + " " + "-".repeat(Math.max(4, WIDTH - title.length() - 5))));
    }

    public static void printDivider() {
        System.out.println(muted("-".repeat(WIDTH)));
    }

    // ---- Menus ----
    /**
     * Prints a numbered menu with a consistent [0] exit/back option at the bottom.
     *
     * @param title      Menu title
     * @param zeroOption Label for option 0 (e.g. "Logout" or "Back"), or null to omit
     * @param options    Numbered options starting at 1
     */
    public static void printMenu(String title, String zeroOption, String... options) {
        printHeader(title);
        for (int i = 0; i < options.length; i++) {
            System.out.printf("  %s %s%n", primary("[" + (i + 1) + "]"), options[i]);
        }
        if (zeroOption != null && !zeroOption.isBlank()) {
            printDivider();
            System.out.printf("  %s %s%n", muted("[0]"), muted(zeroOption));
        }
        System.out.println();
    }

    // ---- Status & Phase Formatting ----
    public static void printSuccess(String message) {
        System.out.println(success("[OK] " + message));
    }

    public static void printError(String message) {
        System.out.println(error("[ERROR] " + message));
    }

    public static void printWarning(String message) {
        System.out.println(warning("[!] " + message));
    }

    public static void printInfo(String message) {
        System.out.println(accent("[i] " + message));
    }

    public static void printEmptyState(String message) {
        System.out.println(muted("  (No records found: " + message + ")"));
    }

    public static String formatPhase(TaskPhase phase) {
        if (phase == null) return muted("UNKNOWN");
        return formatPhase(phase.getName());
    }

    public static String formatPhase(String phaseName) {
        if (phaseName == null) return muted("UNKNOWN");
        String upper = phaseName.trim().toUpperCase();
        return switch (upper) {
            case "PENDING"     -> warning("[" + upper + "]");
            case "ASSIGNED"    -> accent("[" + upper + "]");
            case "IN_PROGRESS" -> style(ANSI_MAGENTA, "[" + upper + "]");
            case "COMPLETED"   -> success("[" + upper + "]");
            case "CANCELED", "CANCELLED" -> error("[" + upper + "]");
            default            -> bold("[" + upper + "]");
        };
    }

    // ---- Key-Value & Table Rendering ----
    public static void printKeyValue(String label, String value) {
        System.out.printf("  %-18s : %s%n", bold(label), value == null ? "-" : value);
    }

    /**
     * Renders an aligned ASCII table.
     *
     * @param headers Column headers
     * @param rows    List of row arrays (each matching headers.length)
     */
    public static void printTable(String[] headers, List<String[]> rows) {
        if (rows == null || rows.isEmpty()) {
            printEmptyState("nothing to display");
            return;
        }

        int cols = headers.length;
        int[] widths = new int[cols];
        for (int c = 0; c < cols; c++) {
            widths[c] = headers[c].length();
        }
        for (String[] row : rows) {
            for (int c = 0; c < cols && c < row.length; c++) {
                String cell = row[c] == null ? "" : row[c];
                widths[c] = Math.max(widths[c], cell.length());
            }
        }

        String border = buildTableBorder(widths);
        System.out.println(muted(border));
        printTableRow(headers, widths, true);
        System.out.println(muted(border));
        for (String[] row : rows) {
            printTableRow(row, widths, false);
        }
        System.out.println(muted(border));
    }

    private static String buildTableBorder(int[] widths) {
        StringBuilder sb = new StringBuilder("+");
        for (int w : widths) {
            sb.append("-".repeat(w + 2)).append("+");
        }
        return sb.toString();
    }

    private static void printTableRow(String[] row, int[] widths, boolean isHeader) {
        StringBuilder sb = new StringBuilder("|");
        for (int c = 0; c < widths.length; c++) {
            String cell = (c < row.length && row[c] != null) ? row[c] : "";
            String padded = String.format(" %-" + widths[c] + "s ", cell);
            sb.append(isHeader ? bold(padded) : padded).append("|");
        }
        System.out.println(sb);
    }

    // ---- Safe Console Input Helpers ----
    public static String promptString(String label) {
        while (true) {
            System.out.print(primary("> ") + label + ": ");
            String input = SCANNER.nextLine().trim();
            if (!input.isEmpty()) {
                return input;
            }
            printWarning("Input cannot be empty. Please try again.");
        }
    }

    /**
     * Prompts for an optional value; pressing Enter returns currentValue unchanged.
     */
    public static String promptOptionalString(String label, String currentValue) {
        System.out.print(primary("> ") + label + " [" + (currentValue == null ? "" : currentValue) + "]: ");
        String input = SCANNER.nextLine().trim();
        return input.isEmpty() ? currentValue : input;
    }

    public static int promptInt(String label, int min, int max) {
        while (true) {
            System.out.print(primary("> ") + label + " (" + min + "-" + max + "): ");
            String raw = SCANNER.nextLine().trim();
            try {
                int val = Integer.parseInt(raw);
                if (val >= min && val <= max) {
                    return val;
                }
                printWarning("Please enter a number between " + min + " and " + max + ".");
            } catch (NumberFormatException e) {
                printWarning("Invalid number. Please try again.");
            }
        }
    }

    public static double promptPositiveDouble(String label) {
        while (true) {
            System.out.print(primary("> ") + label + ": ");
            String raw = SCANNER.nextLine().trim();
            try {
                double val = Double.parseDouble(raw);
                if (val > 0) {
                    return val;
                }
                printWarning("Value must be greater than 0.");
            } catch (NumberFormatException e) {
                printWarning("Invalid decimal number. Please try again.");
            }
        }
    }

    public static LocalDate promptDate(String label) {
        while (true) {
            System.out.print(primary("> ") + label + " (yyyy-MM-dd): ");
            String raw = SCANNER.nextLine().trim();
            try {
                return LocalDate.parse(raw, DATE_FORMAT);
            } catch (DateTimeParseException e) {
                printWarning("Invalid date format. Expected yyyy-MM-dd (e.g. 2026-12-04).");
            }
        }
    }

    /**
     * Prompts for an optional date; pressing Enter returns null.
     */
    public static LocalDate promptOptionalDate(String label) {
        while (true) {
            System.out.print(primary("> ") + label + " (yyyy-MM-dd, or Enter to skip): ");
            String raw = SCANNER.nextLine().trim();
            if (raw.isEmpty()) {
                return null;
            }
            try {
                return LocalDate.parse(raw, DATE_FORMAT);
            } catch (DateTimeParseException e) {
                printWarning("Invalid date format. Expected yyyy-MM-dd.");
            }
        }
    }

    public static boolean promptConfirm(String label) {
        while (true) {
            System.out.print(warning("> ") + label + " (y/n): ");
            String raw = SCANNER.nextLine().trim().toLowerCase();
            if (raw.equals("y") || raw.equals("yes")) return true;
            if (raw.equals("n") || raw.equals("no")) return false;
            printWarning("Please answer 'y' or 'n'.");
        }
    }

    public static void pause() {
        System.out.print(muted("\nPress Enter to continue..."));
        SCANNER.nextLine();
    }

    private static String centerText(String text, int width) {
        if (text.length() >= width) return text;
        int left = (width - text.length()) / 2;
        return " ".repeat(left) + text;
    }

    // =========================================================================
    // Swing GUI Design System & Shared Components
    // =========================================================================

    public static final Color BG_CANVAS      = new Color(241, 245, 249);
    public static final Color BG_SURFACE     = Color.WHITE;
    public static final Color BG_HEADER      = new Color(15, 23, 42);
    public static final Color BG_SUBHEADER   = new Color(30, 41, 59);
    public static final Color BG_ROW_ALT     = new Color(248, 250, 252);
    public static final Color BG_SELECTION   = new Color(224, 242, 254);

    public static final Color SWING_PRIMARY  = new Color(2, 132, 199);
    public static final Color SWING_ACCENT   = new Color(79, 70, 229);
    public static final Color SWING_SUCCESS  = new Color(22, 163, 74);
    public static final Color SWING_WARNING  = new Color(217, 119, 6);
    public static final Color SWING_DANGER   = new Color(220, 38, 38);

    public static final Color TEXT_PRIMARY   = new Color(15, 23, 42);
    public static final Color TEXT_SECONDARY = new Color(71, 85, 105);
    public static final Color BORDER_SUBTLE  = new Color(203, 213, 225);

    public static final Font FONT_TITLE      = new Font("Segoe UI", Font.BOLD, 20);
    public static final Font FONT_SUBTITLE   = new Font("Segoe UI", Font.PLAIN, 13);
    public static final Font FONT_SECTION    = new Font("Segoe UI", Font.BOLD, 14);
    public static final Font FONT_BODY       = new Font("Segoe UI", Font.PLAIN, 13);
    public static final Font FONT_BOLD       = new Font("Segoe UI", Font.BOLD, 13);
    public static final Font FONT_SMALL      = new Font("Segoe UI", Font.PLAIN, 12);

    private static boolean lookAndFeelInitialized = false;

    public static void initSwingLookAndFeel() {
        if (lookAndFeelInitialized) {
            return;
        }
        lookAndFeelInitialized = true;
        try {
            for (UIManager.LookAndFeelInfo info : UIManager.getInstalledLookAndFeels()) {
                if ("Nimbus".equals(info.getName())) {
                    UIManager.setLookAndFeel(info.getClassName());
                    break;
                }
            }
        } catch (Exception ignored) {
            // Fall back to default L&F
        }
        UIManager.put("control", BG_CANVAS);
        UIManager.put("Panel.background", BG_CANVAS);
        UIManager.put("OptionPane.background", BG_SURFACE);
        UIManager.put("OptionPane.messageForeground", TEXT_PRIMARY);
        UIManager.put("Label.font", FONT_BODY);
        UIManager.put("Button.font", FONT_BOLD);
        UIManager.put("TextField.font", FONT_BODY);
        UIManager.put("PasswordField.font", FONT_BODY);
        UIManager.put("TextArea.font", FONT_BODY);
        UIManager.put("ComboBox.font", FONT_BODY);
        UIManager.put("Table.font", FONT_BODY);
        UIManager.put("TabbedPane.font", FONT_BOLD);
    }

    public static void runOnEdt(Runnable action) {
        initSwingLookAndFeel();
        if (SwingUtilities.isEventDispatchThread()) {
            action.run();
        } else {
            SwingUtilities.invokeLater(action);
        }
    }

    public static JFrame createFrame(String title, int width, int height) {
        initSwingLookAndFeel();
        JFrame frame = new JFrame(title + " — Maintenance & Service Request System");
        frame.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        frame.setSize(width, height);
        frame.setMinimumSize(new Dimension(Math.min(width, 860), Math.min(height, 580)));
        frame.setLocationRelativeTo(null);
        frame.getContentPane().setBackground(BG_CANVAS);
        frame.setLayout(new BorderLayout());
        return frame;
    }

    public static JPanel createTopBar(String title, String subtitle, JComponent... rightActions) {
        JPanel bar = new JPanel(new BorderLayout(16, 8));
        bar.setBackground(BG_HEADER);
        bar.setBorder(new EmptyBorder(14, 20, 14, 20));

        JPanel titleBox = new JPanel();
        titleBox.setOpaque(false);
        titleBox.setLayout(new BoxLayout(titleBox, BoxLayout.Y_AXIS));

        JLabel titleLbl = new JLabel(title);
        titleLbl.setFont(FONT_TITLE);
        titleLbl.setForeground(Color.WHITE);

        JLabel subLbl = new JLabel(subtitle);
        subLbl.setFont(FONT_SUBTITLE);
        subLbl.setForeground(new Color(148, 163, 184));

        titleBox.add(titleLbl);
        titleBox.add(Box.createVerticalStrut(2));
        titleBox.add(subLbl);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        if (rightActions != null) {
            for (JComponent comp : rightActions) {
                if (comp != null) {
                    actions.add(comp);
                }
            }
        }

        bar.add(titleBox, BorderLayout.WEST);
        bar.add(actions, BorderLayout.EAST);
        return bar;
    }

    public static JButton createPrimaryButton(String text) {
        return createStyledButton(text, SWING_PRIMARY, Color.WHITE);
    }

    public static JButton createSuccessButton(String text) {
        return createStyledButton(text, SWING_SUCCESS, Color.WHITE);
    }

    public static JButton createWarningButton(String text) {
        return createStyledButton(text, SWING_WARNING, Color.WHITE);
    }

    public static JButton createDangerButton(String text) {
        return createStyledButton(text, SWING_DANGER, Color.WHITE);
    }

    public static JButton createSecondaryButton(String text) {
        return createStyledButton(text, new Color(226, 232, 240), TEXT_PRIMARY);
    }

    public static JButton createHeaderButton(String text) {
        return createStyledButton(text, BG_SUBHEADER, Color.WHITE);
    }

    public static JButton createStyledButton(String text, Color bg, Color fg) {
        JButton btn = new JButton(text);
        btn.setFont(FONT_BOLD);
        btn.setBackground(bg);
        btn.setForeground(fg);
        btn.setFocusPainted(false);
        btn.setOpaque(true);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setBorder(new EmptyBorder(8, 14, 8, 14));
        return btn;
    }

    public static JPanel createCardPanel(String title) {
        JPanel card = new JPanel(new BorderLayout(10, 10));
        card.setBackground(BG_SURFACE);
        Border line = new LineBorder(BORDER_SUBTLE, 1, true);
        Border pad = new EmptyBorder(14, 16, 14, 16);
        card.setBorder(BorderFactory.createCompoundBorder(line, pad));
        if (title != null && !title.isBlank()) {
            JLabel hdr = new JLabel(title);
            hdr.setFont(FONT_SECTION);
            hdr.setForeground(TEXT_PRIMARY);
            hdr.setBorder(new EmptyBorder(0, 0, 6, 0));
            card.add(hdr, BorderLayout.NORTH);
        }
        return card;
    }

    public static JPanel createStatCard(String label, String value, Color accentColor) {
        JPanel card = createCardPanel(null);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(3, 0, 0, 0, accentColor),
                BorderFactory.createCompoundBorder(new LineBorder(BORDER_SUBTLE, 1), new EmptyBorder(10, 14, 10, 14))
        ));
        JPanel stack = new JPanel();
        stack.setOpaque(false);
        stack.setLayout(new BoxLayout(stack, BoxLayout.Y_AXIS));

        JLabel valLbl = new JLabel(value);
        valLbl.setFont(new Font("Segoe UI", Font.BOLD, 22));
        valLbl.setForeground(TEXT_PRIMARY);

        JLabel nameLbl = new JLabel(label);
        nameLbl.setFont(FONT_SMALL);
        nameLbl.setForeground(TEXT_SECONDARY);

        stack.add(valLbl);
        stack.add(Box.createVerticalStrut(2));
        stack.add(nameLbl);
        card.add(stack, BorderLayout.CENTER);
        return card;
    }

    public static DefaultTableModel createNonEditableTableModel(String... columns) {
        return new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
    }

    public static JTable createStyledTable(DefaultTableModel model) {
        JTable table = new JTable(model);
        table.setRowHeight(30);
        table.setFont(FONT_BODY);
        table.setForeground(TEXT_PRIMARY);
        table.setBackground(BG_SURFACE);
        table.setSelectionBackground(BG_SELECTION);
        table.setSelectionForeground(TEXT_PRIMARY);
        table.setGridColor(new Color(226, 232, 240));
        table.setShowHorizontalLines(true);
        table.setShowVerticalLines(false);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setAutoCreateRowSorter(true);
        table.setFillsViewportHeight(true);

        JTableHeader header = table.getTableHeader();
        header.setFont(FONT_BOLD);
        header.setBackground(new Color(241, 245, 249));
        header.setForeground(TEXT_PRIMARY);
        header.setPreferredSize(new Dimension(header.getPreferredSize().width, 34));
        header.setReorderingAllowed(false);

        table.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable tbl, Object val, boolean isSelected,
                                                           boolean hasFocus, int row, int col) {
                Component c = super.getTableCellRendererComponent(tbl, val, isSelected, hasFocus, row, col);
                setBorder(new EmptyBorder(0, 8, 0, 8));
                if (!isSelected) {
                    c.setBackground(row % 2 == 0 ? BG_SURFACE : BG_ROW_ALT);
                    c.setForeground(TEXT_PRIMARY);
                }
                return c;
            }
        });
        return table;
    }

    public static void applyPhaseColumnRenderer(JTable table, int phaseColumnIndex) {
        if (phaseColumnIndex < 0 || phaseColumnIndex >= table.getColumnCount()) {
            return;
        }
        table.getColumnModel().getColumn(phaseColumnIndex).setCellRenderer(new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable tbl, Object val, boolean isSelected,
                                                           boolean hasFocus, int row, int col) {
                JLabel lbl = (JLabel) super.getTableCellRendererComponent(tbl, val, isSelected, hasFocus, row, col);
                lbl.setHorizontalAlignment(SwingConstants.CENTER);
                lbl.setFont(FONT_BOLD);
                String phase = val == null ? "" : val.toString().trim().toUpperCase();
                if (!isSelected) {
                    lbl.setBackground(row % 2 == 0 ? BG_SURFACE : BG_ROW_ALT);
                }
                switch (phase) {
                    case "PENDING" -> lbl.setForeground(SWING_WARNING);
                    case "ASSIGNED" -> lbl.setForeground(SWING_PRIMARY);
                    case "IN_PROGRESS" -> lbl.setForeground(SWING_ACCENT);
                    case "COMPLETED" -> lbl.setForeground(SWING_SUCCESS);
                    case "CANCELED", "CANCELLED" -> lbl.setForeground(SWING_DANGER);
                    default -> lbl.setForeground(TEXT_PRIMARY);
                }
                return lbl;
            }
        });
    }

    public static JTextField createTextField(int cols) {
        JTextField tf = new JTextField(cols);
        tf.setFont(FONT_BODY);
        tf.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(BORDER_SUBTLE, 1, true),
                new EmptyBorder(6, 8, 6, 8)
        ));
        return tf;
    }

    public static JPasswordField createPasswordField(int cols) {
        JPasswordField pf = new JPasswordField(cols);
        pf.setFont(FONT_BODY);
        pf.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(BORDER_SUBTLE, 1, true),
                new EmptyBorder(6, 8, 6, 8)
        ));
        return pf;
    }

    public static JTextArea createTextArea(int rows, int cols) {
        JTextArea ta = new JTextArea(rows, cols);
        ta.setFont(FONT_BODY);
        ta.setLineWrap(true);
        ta.setWrapStyleWord(true);
        ta.setBorder(new EmptyBorder(6, 8, 6, 8));
        return ta;
    }

    public static void showSuccess(Component parent, String message) {
        JOptionPane.showMessageDialog(parent, message, "Success", JOptionPane.INFORMATION_MESSAGE);
    }

    public static void showError(Component parent, String message) {
        JOptionPane.showMessageDialog(parent, message, "Error", JOptionPane.ERROR_MESSAGE);
    }

    public static void showWarning(Component parent, String message) {
        JOptionPane.showMessageDialog(parent, message, "Warning", JOptionPane.WARNING_MESSAGE);
    }

    public static boolean confirm(Component parent, String title, String message) {
        return JOptionPane.showConfirmDialog(parent, message, title,
                JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE) == JOptionPane.YES_OPTION;
    }

    public static String formatUserForUi(DataStore store, String userId) {
        if (userId == null || userId.isBlank()) {
            return "Unassigned";
        }
        if (store == null) {
            return userId;
        }
        User u = store.findUserById(userId.trim());
        return u == null ? userId : u.getId() + " (" + u.getName() + ")";
    }

    public static void saveStoreQuietly(DataStore store) {
        if (store == null) return;
        try {
            new FileStorageService().save(store);
        } catch (Exception ignored) {
            // Keep UI flow uninterrupted if save fails
        }
    }

    /**
     * Reusable Swing detail + StatusHistory timeline + WorkLogs inspector panel.
     */
    public static JPanel createRequestTimelinePanel(DataStore store, MaintenanceRequest request) {
        JPanel root = new JPanel(new BorderLayout(10, 10));
        root.setBackground(BG_SURFACE);

        if (request == null) {
            JLabel empty = new JLabel("Select a request from the table above to inspect details and StatusHistory timeline.");
            empty.setFont(FONT_BODY);
            empty.setForeground(TEXT_SECONDARY);
            empty.setHorizontalAlignment(SwingConstants.CENTER);
            root.add(empty, BorderLayout.CENTER);
            return root;
        }

        JPanel meta = new JPanel(new GridLayout(0, 4, 10, 6));
        meta.setBackground(BG_ROW_ALT);
        meta.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(BORDER_SUBTLE, 1, true),
                new EmptyBorder(10, 12, 10, 12)
        ));
        addMetaPair(meta, "Request Code:", request.getRequestCode());
        addMetaPair(meta, "Current Phase:", request.getCurrentPhase() != null ? request.getCurrentPhase().getName() : "UNKNOWN");
        addMetaPair(meta, "Title:", request.getTitle());
        addMetaPair(meta, "Request Type:", request.getRequestType() != null ? request.getRequestType().getName() : "-");
        addMetaPair(meta, "Location:", request.getLocation());
        addMetaPair(meta, "Created Date:", request.getCreationDate() != null ? request.getCreationDate().format(DATE_FORMAT) : "-");
        addMetaPair(meta, "Created By:", formatUserForUi(store, request.getCreatedByUserId()));
        addMetaPair(meta, "Assigned Tech:", formatUserForUi(store, request.getAssignedTechnicianId()));
        addMetaPair(meta, "Description:", request.getDescription());
        addMetaPair(meta, "Total Work Hours:", String.format("%.2f hrs", request.getTotalHoursSpent()));

        DefaultTableModel historyModel = createNonEditableTableModel("Step", "Timestamp", "From Phase", "To Phase", "Changed By", "Note");
        List<StatusHistory> history = request.getStatusHistory();
        for (int i = 0; i < history.size(); i++) {
            StatusHistory h = history.get(i);
            String note = (h.getNote() != null && !h.getNote().isBlank()) ? h.getNote() : "-";
            historyModel.addRow(new Object[]{
                    i + 1,
                    h.getTimestamp() != null ? h.getTimestamp().format(DATE_TIME_FORMAT) : "-",
                    h.getOldPhase(),
                    h.getNewPhase(),
                    formatUserForUi(store, h.getChangedByUserId()),
                    note
            });
        }
        JTable historyTable = createStyledTable(historyModel);
        applyPhaseColumnRenderer(historyTable, 3);

        DefaultTableModel workModel = createNonEditableTableModel("Date", "Technician", "Hours", "Work Description");
        for (WorkLog w : request.getWorkLogs()) {
            workModel.addRow(new Object[]{
                    w.getLogDate() != null ? w.getLogDate().format(DATE_TIME_FORMAT) : "-",
                    formatUserForUi(store, w.getTechnicianId()),
                    String.format("%.2f", w.getHoursSpent()),
                    w.getWorkDescription()
            });
        }
        JTable workTable = createStyledTable(workModel);

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("StatusHistory Timeline (" + history.size() + ")", new JScrollPane(historyTable));
        tabs.addTab("Work Logs (" + request.getWorkLogs().size() + ")", new JScrollPane(workTable));

        root.add(meta, BorderLayout.NORTH);
        root.add(tabs, BorderLayout.CENTER);
        return root;
    }

    private static void addMetaPair(JPanel panel, String label, String value) {
        JLabel k = new JLabel(label);
        k.setFont(FONT_BOLD);
        k.setForeground(TEXT_SECONDARY);
        JLabel v = new JLabel(value == null || value.isBlank() ? "-" : value);
        v.setFont(FONT_BODY);
        v.setForeground(TEXT_PRIMARY);
        panel.add(k);
        panel.add(v);
    }
}

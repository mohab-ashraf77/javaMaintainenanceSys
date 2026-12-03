package ui;

import models.TaskPhase;
import models.User;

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
}

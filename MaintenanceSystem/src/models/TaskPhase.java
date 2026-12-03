package models;

import java.io.Serializable;

public class TaskPhase implements Serializable {
    private static final long serialVersionUID = 1L;

    public static final String PENDING = "PENDING";
    public static final String ASSIGNED = "ASSIGNED";
    public static final String IN_PROGRESS = "IN_PROGRESS";
    public static final String COMPLETED = "COMPLETED";
    public static final String CANCELED = "CANCELED";

    private final String id;
    private String name;        // e.g., PENDING, ASSIGNED, IN_PROGRESS, COMPLETED, CANCELED
    private boolean terminal;   // true for COMPLETED or CANCELED

    public TaskPhase(String id, String name, boolean terminal) {
        this.id = id;
        this.name = name;
        this.terminal = terminal;
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public boolean isTerminal() { return terminal; }
    public void setTerminal(boolean terminal) { this.terminal = terminal; }

    public static boolean isCorePhaseName(String name) {
        if (name == null) return false;
        String upper = name.trim().toUpperCase();
        return PENDING.equals(upper)
                || ASSIGNED.equals(upper)
                || IN_PROGRESS.equals(upper)
                || COMPLETED.equals(upper)
                || CANCELED.equals(upper);
    }

    @Override
    public String toString() {
        return name;
    }
}

package models;

import java.io.Serializable;

public class TaskPhase implements Serializable {
    private static final long serialVersionUID = 1L;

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

    @Override
    public String toString() {
        return name;
    }
}

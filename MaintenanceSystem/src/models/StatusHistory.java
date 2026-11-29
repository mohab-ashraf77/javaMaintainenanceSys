package models;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class StatusHistory implements Serializable {
    private static final long serialVersionUID = 1L;

    private final String oldPhase;
    private final String newPhase;
    private final String changedByUserId;
    private final LocalDateTime timestamp;

    public StatusHistory(String oldPhase, String newPhase, String changedByUserId) {
        this.oldPhase = oldPhase;
        this.newPhase = newPhase;
        this.changedByUserId = changedByUserId;
        this.timestamp = LocalDateTime.now();
    }

    public String getOldPhase() { return oldPhase; }
    public String getNewPhase() { return newPhase; }
    public String getChangedByUserId() { return changedByUserId; }
    public LocalDateTime getTimestamp() { return timestamp; }

    @Override
    public String toString() {
        String timeStr = timestamp.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
        return String.format("[%s] %s -> %s (by %s)", timeStr, oldPhase, newPhase, changedByUserId);
    }
}

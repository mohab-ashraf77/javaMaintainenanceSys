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
    private final String note;

    public StatusHistory(String oldPhase, String newPhase, String changedByUserId) {
        this(oldPhase, newPhase, changedByUserId, LocalDateTime.now(), "");
    }

    public StatusHistory(String oldPhase, String newPhase, String changedByUserId, String note) {
        this(oldPhase, newPhase, changedByUserId, LocalDateTime.now(), note);
    }

    public StatusHistory(String oldPhase, String newPhase, String changedByUserId, LocalDateTime timestamp) {
        this(oldPhase, newPhase, changedByUserId, timestamp, "");
    }

    public StatusHistory(String oldPhase, String newPhase, String changedByUserId,
                         LocalDateTime timestamp, String note) {
        this.oldPhase = oldPhase;
        this.newPhase = newPhase;
        this.changedByUserId = changedByUserId;
        this.timestamp = (timestamp != null) ? timestamp : LocalDateTime.now();
        this.note = (note != null) ? note.trim() : "";
    }

    public String getOldPhase() { return oldPhase; }
    public String getNewPhase() { return newPhase; }
    public String getChangedByUserId() { return changedByUserId; }
    public LocalDateTime getTimestamp() { return timestamp; }
    public String getNote() { return note; }

    @Override
    public String toString() {
        String timeStr = timestamp.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
        String noteSuffix = (note != null && !note.isBlank()) ? " [" + note + "]" : "";
        return String.format("[%s] %s -> %s (by %s)%s", timeStr, oldPhase, newPhase, changedByUserId, noteSuffix);
    }
}

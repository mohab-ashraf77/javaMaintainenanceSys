package models;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class WorkLog implements Serializable {
    private static final long serialVersionUID = 1L;

    private final String technicianId;
    private final double hoursSpent;
    private final String workDescription;
    private final LocalDateTime logDate;

    public WorkLog(String technicianId, double hoursSpent, String workDescription) {
        this(technicianId, hoursSpent, workDescription, LocalDateTime.now());
    }

    public WorkLog(String technicianId, double hoursSpent, String workDescription, LocalDateTime logDate) {
        this.technicianId = technicianId;
        this.hoursSpent = hoursSpent;
        this.workDescription = workDescription;
        this.logDate = (logDate != null) ? logDate : LocalDateTime.now();
    }

    public String getTechnicianId() { return technicianId; }
    public double getHoursSpent() { return hoursSpent; }
    public String getWorkDescription() { return workDescription; }
    public LocalDateTime getLogDate() { return logDate; }

    @Override
    public String toString() {
        String timeStr = logDate.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
        return String.format("[%s] Tech %s logged %.2f hrs: %s", timeStr, technicianId, hoursSpent, workDescription);
    }
}

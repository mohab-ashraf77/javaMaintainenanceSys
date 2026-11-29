package models;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class MaintenanceRequest implements Serializable {
    private static final long serialVersionUID = 1L;

    private final String requestCode;
    private String title;
    private String description;
    private String location;
    private RequestType requestType;
    private final String createdByUserId;
    private String assignedTechnicianId; // null until assigned
    private TaskPhase currentPhase;
    private final LocalDate creationDate;
    private final List<StatusHistory> statusHistory;
    private final List<WorkLog> workLogs;

    public MaintenanceRequest(String requestCode, String title, String description,
                              String location, RequestType requestType,
                              String createdByUserId, TaskPhase initialPhase) {
        this.requestCode = requestCode;
        this.title = title;
        this.description = description;
        this.location = location;
        this.requestType = requestType;
        this.createdByUserId = createdByUserId;
        this.currentPhase = initialPhase;
        this.creationDate = LocalDate.now();
        this.statusHistory = new ArrayList<>();
        this.workLogs = new ArrayList<>();
        this.statusHistory.add(new StatusHistory("NONE", initialPhase.getName(), createdByUserId));
    }

    public void changePhase(TaskPhase newPhase, String changedByUserId) {
        String oldName = (this.currentPhase != null) ? this.currentPhase.getName() : "NONE";
        this.currentPhase = newPhase;
        this.statusHistory.add(new StatusHistory(oldName, newPhase.getName(), changedByUserId));
    }

    public void addWorkLog(WorkLog log) {
        this.workLogs.add(log);
    }

    public double getTotalHoursSpent() {
        double total = 0;
        for (WorkLog log : workLogs) {
            total += log.getHoursSpent();
        }
        return total;
    }

    // Getters & Setters
    public String getRequestCode() { return requestCode; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }
    public RequestType getRequestType() { return requestType; }
    public void setRequestType(RequestType requestType) { this.requestType = requestType; }
    public String getCreatedByUserId() { return createdByUserId; }
    public String getAssignedTechnicianId() { return assignedTechnicianId; }
    public void setAssignedTechnicianId(String assignedTechnicianId) { this.assignedTechnicianId = assignedTechnicianId; }
    public TaskPhase getCurrentPhase() { return currentPhase; }
    public LocalDate getCreationDate() { return creationDate; }
    public List<StatusHistory> getStatusHistory() { return statusHistory; }
    public List<WorkLog> getWorkLogs() { return workLogs; }

    @Override
    public String toString() {
        return String.format("[%s] %s | Type: %s | Loc: %s | Status: %s | Tech: %s | Date: %s",
                requestCode, title, requestType.getName(), location, currentPhase.getName(),
                (assignedTechnicianId == null ? "Unassigned" : assignedTechnicianId), creationDate);
    }
}

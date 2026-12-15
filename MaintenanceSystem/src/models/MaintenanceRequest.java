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
    private LocalDate creationDate;
    private final List<StatusHistory> statusHistory;
    private final List<WorkLog> workLogs;

    public MaintenanceRequest(String requestCode, String title, String description,
                              String location, RequestType requestType,
                              String createdByUserId, TaskPhase initialPhase) {
        this(requestCode, title, description, location, requestType, createdByUserId, initialPhase, LocalDate.now(), true);
    }

    public MaintenanceRequest(String requestCode, String title, String description,
                              String location, RequestType requestType,
                              String createdByUserId, TaskPhase initialPhase,
                              LocalDate creationDate) {
        this(requestCode, title, description, location, requestType, createdByUserId, initialPhase, creationDate, true);
    }

    /**
     * Reconstitution constructor for loading persisted requests with explicit creationDate
     * and restored StatusHistory entries without synthesizing an extra initial entry.
     */
    public static MaintenanceRequest reconstitute(String requestCode, String title, String description,
                                                  String location, RequestType requestType,
                                                  String createdByUserId, TaskPhase currentPhase,
                                                  LocalDate creationDate, List<StatusHistory> restoredHistory) {
        MaintenanceRequest req = new MaintenanceRequest(
                requestCode, title, description, location, requestType,
                createdByUserId, currentPhase, creationDate, false
        );
        if (restoredHistory != null && !restoredHistory.isEmpty()) {
            req.statusHistory.addAll(restoredHistory);
        } else if (currentPhase != null) {
            req.statusHistory.add(new StatusHistory("NONE", currentPhase.getName(), createdByUserId));
        }
        return req;
    }

    private MaintenanceRequest(String requestCode, String title, String description,
                               String location, RequestType requestType,
                               String createdByUserId, TaskPhase initialPhase,
                               LocalDate creationDate, boolean recordInitialHistory) {
        this.requestCode = requestCode;
        this.title = title;
        this.description = description;
        this.location = location;
        this.requestType = requestType;
        this.createdByUserId = createdByUserId;
        this.currentPhase = initialPhase;
        this.creationDate = (creationDate != null) ? creationDate : LocalDate.now();
        this.statusHistory = new ArrayList<>();
        this.workLogs = new ArrayList<>();
        if (recordInitialHistory && initialPhase != null) {
            this.statusHistory.add(new StatusHistory("NONE", initialPhase.getName(), createdByUserId));
        }
    }

    public void changePhase(TaskPhase newPhase, String changedByUserId) {
        String oldName = (this.currentPhase != null) ? this.currentPhase.getName() : "NONE";
        this.currentPhase = newPhase;
        this.statusHistory.add(new StatusHistory(oldName, newPhase.getName(), changedByUserId));
    }

    public void addStatusHistory(StatusHistory entry) {
        if (entry != null) {
            this.statusHistory.add(entry);
        }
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
    public void setCreationDate(LocalDate creationDate) {
        if (creationDate != null) {
            this.creationDate = creationDate;
        }
    }
    public List<StatusHistory> getStatusHistory() { return statusHistory; }
    public List<WorkLog> getWorkLogs() { return workLogs; }

    @Override
    public String toString() {
        return String.format("[%s] %s | Type: %s | Loc: %s | Status: %s | Tech: %s | Date: %s",
                requestCode, title, requestType.getName(), location, currentPhase.getName(),
                (assignedTechnicianId == null ? "Unassigned" : assignedTechnicianId), creationDate);
    }
}

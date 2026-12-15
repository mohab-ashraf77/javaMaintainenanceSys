package services;

import models.MaintenanceRequest;
import models.TaskPhase;
import models.Technician;
import models.User;
import models.WorkLog;
import store.DataStore;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class ReportService {
    private final DataStore store;

    public ReportService(DataStore store) {
        this.store = store;
    }

    public List<String[]> getRequestReport() {
        return getRequestReport(null, null, null, null);
    }

    public List<String[]> getRequestReport(LocalDate from, LocalDate to, String typeId, String phaseName) {
        List<String[]> rows = new ArrayList<>();
        String filterTypeId = (typeId == null || typeId.isBlank()) ? null : typeId.trim();
        String filterPhase = (phaseName == null || phaseName.isBlank()) ? null : phaseName.trim();

        for (MaintenanceRequest request : store.getRequests()) {
            LocalDate created = request.getCreationDate();
            if (from != null && (created == null || created.isBefore(from))) {
                continue;
            }
            if (to != null && (created == null || created.isAfter(to))) {
                continue;
            }
            if (filterTypeId != null) {
                if (request.getRequestType() == null
                        || !request.getRequestType().getId().equalsIgnoreCase(filterTypeId)) {
                    continue;
                }
            }
            if (filterPhase != null) {
                if (request.getCurrentPhase() == null
                        || !request.getCurrentPhase().getName().equalsIgnoreCase(filterPhase)) {
                    continue;
                }
            }

            String type = request.getRequestType() != null
                    ? request.getRequestType().getName()
                    : "unknown";
            User employee = store.findUserById(request.getCreatedByUserId());
            String employeeName = employee != null
                    ? employee.getName()
                    : "Unknown";
            User technician = store.findUserById(request.getAssignedTechnicianId());
            String technicianName = technician != null
                    ? technician.getName()
                    : "Unassigned";
            String status = request.getCurrentPhase() != null
                    ? request.getCurrentPhase().getName()
                    : "Unknown";
            rows.add(new String[]{
                    request.getRequestCode(),
                    request.getTitle(),
                    type,
                    employeeName,
                    technicianName,
                    status,
                    created != null ? created.toString() : "-"
            });
        }
        return rows;
    }

    public List<String[]> getTechnicianWorkloadReport() {
        List<String[]> rows = new ArrayList<>();
        for (User user : store.getUsers()) {
            if (!(user instanceof Technician tech)) {
                continue;
            }
            int pendingAssignedCount = 0;
            int inProgressCount = 0;
            int completedCount = 0;
            double loggedHours = 0.0;

            for (MaintenanceRequest req : store.getRequests()) {
                if (req.getAssignedTechnicianId() != null
                        && req.getAssignedTechnicianId().equalsIgnoreCase(tech.getId())) {
                    String phase = req.getCurrentPhase() != null ? req.getCurrentPhase().getName() : "";
                    if (TaskPhase.ASSIGNED.equalsIgnoreCase(phase)) pendingAssignedCount++;
                    else if (TaskPhase.IN_PROGRESS.equalsIgnoreCase(phase)) inProgressCount++;
                    else if (TaskPhase.COMPLETED.equalsIgnoreCase(phase)) completedCount++;
                }
                for (WorkLog log : req.getWorkLogs()) {
                    if (log.getTechnicianId() != null && log.getTechnicianId().equalsIgnoreCase(tech.getId())) {
                        loggedHours += log.getHoursSpent();
                    }
                }
            }

            int totalAssigned = pendingAssignedCount + inProgressCount + completedCount;
            rows.add(new String[]{
                    tech.getId(),
                    tech.getName(),
                    tech.getSpecialty(),
                    String.valueOf(pendingAssignedCount),
                    String.valueOf(inProgressCount),
                    String.valueOf(completedCount),
                    String.valueOf(totalAssigned),
                    String.format("%.2f", loggedHours)
            });
        }
        return rows;
    }

    public List<String[]> getCompletionTimeReport() {
        List<String[]> rows = new ArrayList<>();
        for (MaintenanceRequest req : store.getRequests()) {
            if (req.getCurrentPhase() == null
                    || !TaskPhase.COMPLETED.equalsIgnoreCase(req.getCurrentPhase().getName())) {
                continue;
            }
            String techName = "Unassigned";
            if (req.getAssignedTechnicianId() != null) {
                User tech = store.findUserById(req.getAssignedTechnicianId());
                techName = tech != null ? tech.getName() : req.getAssignedTechnicianId();
            }

            LocalDateTime start = req.getStatusHistory().isEmpty()
                    ? null
                    : req.getStatusHistory().get(0).getTimestamp();
            LocalDateTime end = req.getStatusHistory().isEmpty()
                    ? null
                    : req.getStatusHistory().get(req.getStatusHistory().size() - 1).getTimestamp();
            String elapsed = (start != null && end != null)
                    ? Duration.between(start, end).toMinutes() + " min"
                    : "-";

            rows.add(new String[]{
                    req.getRequestCode(),
                    req.getTitle(),
                    techName,
                    String.format("%.2f hrs", req.getTotalHoursSpent()),
                    elapsed,
                    req.getCreationDate() != null ? req.getCreationDate().toString() : "-"
            });
        }
        return rows;
    }
}

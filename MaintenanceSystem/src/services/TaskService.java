package services;

import models.MaintenanceRequest;
import models.RequestType;
import models.StatusHistory;
import models.Supervisor;
import models.TaskPhase;
import models.Technician;
import models.User;
import models.WorkLog;
import store.DataStore;

import java.util.ArrayList;
import java.util.List;

/**
 * Service handling supervisor task assignment/reassignment, strict TaskPhase
 * state-machine transitions, technician execution, and work log recording.
 */
public class TaskService {
    private final DataStore store;

    public TaskService(DataStore store) {
        if (store == null) {
            throw new IllegalArgumentException("DataStore cannot be null.");
        }
        this.store = store;
    }

    // ---- Query Helpers ----

    public List<MaintenanceRequest> getAllRequests() {
        return new ArrayList<>(store.getRequests());
    }

    public List<MaintenanceRequest> getUnassignedRequests() {
        List<MaintenanceRequest> result = new ArrayList<>();
        for (MaintenanceRequest request : store.getRequests()) {
            TaskPhase phase = request.getCurrentPhase();
            boolean isTerminal = phase != null && phase.isTerminal();
            boolean isPending = phase != null && TaskPhase.PENDING.equalsIgnoreCase(phase.getName());
            boolean hasNoTech = request.getAssignedTechnicianId() == null || request.getAssignedTechnicianId().isBlank();
            if (!isTerminal && isPending && hasNoTech) {
                result.add(request);
            }
        }
        return result;
    }

    public List<MaintenanceRequest> getReassignableRequests() {
        List<MaintenanceRequest> result = new ArrayList<>();
        for (MaintenanceRequest request : store.getRequests()) {
            TaskPhase phase = request.getCurrentPhase();
            boolean isTerminal = phase != null && phase.isTerminal();
            boolean isPending = phase != null && TaskPhase.PENDING.equalsIgnoreCase(phase.getName());
            boolean hasTech = request.getAssignedTechnicianId() != null && !request.getAssignedTechnicianId().isBlank();
            if (!isTerminal && !isPending && hasTech) {
                result.add(request);
            }
        }
        return result;
    }

    public List<MaintenanceRequest> getTasksForTechnician(String technicianId) {
        List<MaintenanceRequest> result = new ArrayList<>();
        if (technicianId == null || technicianId.isBlank()) {
            return result;
        }
        String targetId = technicianId.trim();
        for (MaintenanceRequest request : store.getRequests()) {
            String assignedId = request.getAssignedTechnicianId();
            if (assignedId != null && assignedId.equalsIgnoreCase(targetId)) {
                result.add(request);
            }
        }
        return result;
    }

    public List<MaintenanceRequest> getTasksForTechnicianInPhase(String technicianId, String phaseName) {
        List<MaintenanceRequest> result = new ArrayList<>();
        if (phaseName == null || phaseName.isBlank()) {
            return result;
        }
        for (MaintenanceRequest request : getTasksForTechnician(technicianId)) {
            TaskPhase phase = request.getCurrentPhase();
            if (phase != null && phase.getName().equalsIgnoreCase(phaseName.trim())) {
                result.add(request);
            }
        }
        return result;
    }

    public List<Technician> getAllTechnicians() {
        List<Technician> technicians = new ArrayList<>();
        for (User user : store.getUsers()) {
            if (user instanceof Technician) {
                technicians.add((Technician) user);
            }
        }
        return technicians;
    }

    public List<Technician> getMatchingTechnicians(RequestType requestType) {
        List<Technician> matches = new ArrayList<>();
        for (Technician tech : getAllTechnicians()) {
            if (isSpecialtyMatch(tech, requestType)) {
                matches.add(tech);
            }
        }
        return matches;
    }

    public int getActiveTaskCountForTechnician(String technicianId) {
        int count = 0;
        for (MaintenanceRequest request : getTasksForTechnician(technicianId)) {
            TaskPhase phase = request.getCurrentPhase();
            if (phase != null && !phase.isTerminal()) {
                count++;
            }
        }
        return count;
    }

    public MaintenanceRequest getRequestOrThrow(String requestCode) {
        if (requestCode == null || requestCode.isBlank()) {
            throw new IllegalArgumentException("Request code cannot be empty.");
        }
        MaintenanceRequest request = store.findRequestByCode(requestCode.trim());
        if (request == null) {
            throw new IllegalArgumentException("Maintenance request not found: " + requestCode.trim());
        }
        return request;
    }

    public MaintenanceRequest getTaskForTechnician(String requestCode, String technicianId) {
        Technician tech = validateTechnician(technicianId);
        MaintenanceRequest request = getRequestOrThrow(requestCode);
        ensureAssignedToTechnician(request, tech);
        return request;
    }

    public String formatUserDisplay(String userId) {
        if (userId == null || userId.isBlank()) {
            return "Unassigned";
        }
        User user = store.findUserById(userId.trim());
        if (user == null) {
            return userId;
        }
        return user.getId() + " (" + user.getName() + ")";
    }

    // ---- Supervisor Assignment & Reassignment ----

    /**
     * Assigns an unassigned PENDING request to a Technician whose specialty matches
     * the request type, transitioning PENDING -> ASSIGNED and recording StatusHistory.
     */
    public void assignTask(String requestCode, String technicianId, String supervisorId) {
        Supervisor supervisor = validateSupervisor(supervisorId);
        MaintenanceRequest request = getRequestOrThrow(requestCode);
        Technician technician = validateTechnician(technicianId);

        TaskPhase currentPhase = requireCurrentPhase(request);
        blockIfTerminal(request, currentPhase);

        if (!TaskPhase.PENDING.equalsIgnoreCase(currentPhase.getName())
                || (request.getAssignedTechnicianId() != null && !request.getAssignedTechnicianId().isBlank())) {
            throw new IllegalStateException("Request " + request.getRequestCode()
                    + " is already assigned or in phase '" + currentPhase.getName()
                    + "'. Use reassign instead.");
        }

        validateSpecialtyMatch(technician, request.getRequestType());

        TaskPhase assignedPhase = requirePhase(TaskPhase.ASSIGNED);
        if (!isValidTransition(currentPhase, assignedPhase)) {
            throw new IllegalStateException("Invalid phase transition from '"
                    + currentPhase.getName() + "' to '" + assignedPhase.getName() + "'.");
        }

        request.setAssignedTechnicianId(technician.getId());
        request.changePhase(assignedPhase, supervisor.getId());
    }

    /**
     * Reassigns an already-assigned, non-terminal request to a different Technician
     * with matching specialty while preserving all prior WorkLog entries.
     */
    public void reassignTask(String requestCode, String newTechnicianId, String supervisorId) {
        Supervisor supervisor = validateSupervisor(supervisorId);
        MaintenanceRequest request = getRequestOrThrow(requestCode);
        Technician newTechnician = validateTechnician(newTechnicianId);

        TaskPhase currentPhase = requireCurrentPhase(request);
        blockIfTerminal(request, currentPhase);

        String currentTechId = request.getAssignedTechnicianId();
        if (TaskPhase.PENDING.equalsIgnoreCase(currentPhase.getName())
                || currentTechId == null || currentTechId.isBlank()) {
            throw new IllegalStateException("Request " + request.getRequestCode()
                    + " is currently unassigned (PENDING). Assign it before reassigning.");
        }

        if (currentTechId.equalsIgnoreCase(newTechnician.getId())) {
            throw new IllegalArgumentException("Request " + request.getRequestCode()
                    + " is already assigned to technician " + newTechnician.getId() + ".");
        }

        validateSpecialtyMatch(newTechnician, request.getRequestType());

        // Preserve all existing WorkLog entries and keep current monotonic phase (ASSIGNED or IN_PROGRESS).
        String phaseName = currentPhase.getName();
        request.setAssignedTechnicianId(newTechnician.getId());
        request.addStatusHistory(new StatusHistory(
                phaseName,
                phaseName,
                supervisor.getId(),
                "REASSIGNED " + currentTechId + " -> " + newTechnician.getId()
        ));
    }

    // ---- Strict State-Machine Enforcement ----

    /**
     * Enforces valid forward TaskPhase transitions:
     * PENDING -> ASSIGNED -> IN_PROGRESS -> COMPLETED.
     */
    public boolean isValidTransition(TaskPhase fromPhase, TaskPhase toPhase) {
        if (fromPhase == null || toPhase == null) {
            return false;
        }
        if (fromPhase.isTerminal()) {
            return false;
        }
        String from = fromPhase.getName() == null ? "" : fromPhase.getName().trim().toUpperCase();
        String to = toPhase.getName() == null ? "" : toPhase.getName().trim().toUpperCase();
        if (from.isEmpty() || from.equals(to)) {
            return false;
        }
        return (TaskPhase.PENDING.equals(from) && TaskPhase.ASSIGNED.equals(to))
                || (TaskPhase.ASSIGNED.equals(from) && TaskPhase.IN_PROGRESS.equals(to))
                || (TaskPhase.IN_PROGRESS.equals(from) && TaskPhase.COMPLETED.equals(to));
    }

    /**
     * Transitions a request to targetPhaseName, enforcing terminal-phase blocks,
     * valid forward state-machine transitions, actor authorization, and auto-recording StatusHistory.
     */
    public void updateTaskPhase(String requestCode, String targetPhaseName, String actorUserId) {
        if (actorUserId == null || actorUserId.isBlank()) {
            throw new IllegalArgumentException("Actor user ID cannot be empty.");
        }
        User actor = store.findUserById(actorUserId.trim());
        if (actor == null) {
            throw new IllegalArgumentException("User not found: " + actorUserId.trim());
        }

        MaintenanceRequest request = getRequestOrThrow(requestCode);
        TaskPhase currentPhase = requireCurrentPhase(request);
        blockIfTerminal(request, currentPhase);

        TaskPhase targetPhase = requirePhase(targetPhaseName);
        if (!isValidTransition(currentPhase, targetPhase)) {
            throw new IllegalStateException("Invalid phase transition for " + request.getRequestCode()
                    + ": '" + currentPhase.getName() + "' -> '" + targetPhase.getName()
                    + "'. Allowed sequence: PENDING -> ASSIGNED -> IN_PROGRESS -> COMPLETED.");
        }

        if (TaskPhase.ASSIGNED.equalsIgnoreCase(targetPhase.getName())) {
            if (!(actor instanceof Supervisor)) {
                throw new SecurityException("Only a Supervisor can move a request to ASSIGNED.");
            }
            if (request.getAssignedTechnicianId() == null || request.getAssignedTechnicianId().isBlank()) {
                throw new IllegalStateException("Cannot transition to ASSIGNED without an assigned technician. Use assignTask().");
            }
        } else {
            Technician tech = validateTechnician(actor.getId());
            ensureAssignedToTechnician(request, tech);
        }

        request.changePhase(targetPhase, actor.getId());
    }

    // ---- Technician Execution & Work Logs ----

    public void startTask(String requestCode, String technicianId) {
        updateTaskPhase(requestCode, TaskPhase.IN_PROGRESS, technicianId);
    }

    public void completeTask(String requestCode, String technicianId) {
        updateTaskPhase(requestCode, TaskPhase.COMPLETED, technicianId);
    }

    /**
     * Validates that the technician owns the task and the task is currently IN_PROGRESS
     * so work logs can be recorded.
     */
    public MaintenanceRequest validateCanLogWork(String requestCode, String technicianId) {
        MaintenanceRequest request = getTaskForTechnician(requestCode, technicianId);
        TaskPhase currentPhase = requireCurrentPhase(request);
        blockIfTerminal(request, currentPhase);
        if (!TaskPhase.IN_PROGRESS.equalsIgnoreCase(currentPhase.getName())) {
            throw new IllegalStateException("Cannot log work while task " + request.getRequestCode()
                    + " is in phase '" + currentPhase.getName() + "'. Start the task (IN_PROGRESS) first.");
        }
        return request;
    }

    public WorkLog logWork(String requestCode, String technicianId, double hoursSpent, String workDescription) {
        MaintenanceRequest request = validateCanLogWork(requestCode, technicianId);

        if (Double.isNaN(hoursSpent) || Double.isInfinite(hoursSpent) || hoursSpent <= 0) {
            throw new IllegalArgumentException("Hours spent must be a positive number greater than 0.");
        }
        if (workDescription == null || workDescription.isBlank()) {
            throw new IllegalArgumentException("Work description cannot be empty.");
        }

        WorkLog entry = new WorkLog(request.getAssignedTechnicianId(), hoursSpent, workDescription.trim());
        request.addWorkLog(entry);
        return entry;
    }

    // ---- Validation Helpers ----

    private Supervisor validateSupervisor(String supervisorId) {
        if (supervisorId == null || supervisorId.isBlank()) {
            throw new IllegalArgumentException("Supervisor ID cannot be empty.");
        }
        User user = store.findUserById(supervisorId.trim());
        if (user == null) {
            throw new IllegalArgumentException("Supervisor not found: " + supervisorId.trim());
        }
        if (!(user instanceof Supervisor) || !"SUPERVISOR".equalsIgnoreCase(user.getRole())) {
            throw new SecurityException("User " + user.getId() + " does not have SUPERVISOR role.");
        }
        return (Supervisor) user;
    }

    private Technician validateTechnician(String technicianId) {
        if (technicianId == null || technicianId.isBlank()) {
            throw new IllegalArgumentException("Technician ID cannot be empty.");
        }
        User user = store.findUserById(technicianId.trim());
        if (user == null) {
            throw new IllegalArgumentException("Technician not found: " + technicianId.trim());
        }
        if (!(user instanceof Technician) || !"TECHNICIAN".equalsIgnoreCase(user.getRole())) {
            throw new IllegalArgumentException("User " + user.getId() + " is not a TECHNICIAN (role: " + user.getRole() + ").");
        }
        return (Technician) user;
    }

    private void ensureAssignedToTechnician(MaintenanceRequest request, Technician technician) {
        String assignedId = request.getAssignedTechnicianId();
        if (assignedId == null || !assignedId.equalsIgnoreCase(technician.getId())) {
            throw new SecurityException("Access denied: Request " + request.getRequestCode()
                    + " is not assigned to technician " + technician.getId() + ".");
        }
    }

    private boolean isSpecialtyMatch(Technician technician, RequestType requestType) {
        if (technician == null || requestType == null) {
            return false;
        }
        String specialty = technician.getSpecialty();
        String typeName = requestType.getName();
        if (specialty == null || specialty.isBlank() || typeName == null || typeName.isBlank()) {
            return false;
        }
        return specialty.trim().equalsIgnoreCase(typeName.trim());
    }

    private void validateSpecialtyMatch(Technician technician, RequestType requestType) {
        if (requestType == null) {
            throw new IllegalStateException("Request has no RequestType configured.");
        }
        if (!isSpecialtyMatch(technician, requestType)) {
            throw new IllegalArgumentException("Technician " + technician.getId()
                    + " specialty '" + technician.getSpecialty()
                    + "' does not match request type '" + requestType.getName() + "'.");
        }
    }

    private TaskPhase requireCurrentPhase(MaintenanceRequest request) {
        TaskPhase current = request.getCurrentPhase();
        if (current == null) {
            throw new IllegalStateException("Request " + request.getRequestCode() + " has no current phase.");
        }
        return current;
    }

    private TaskPhase requirePhase(String phaseName) {
        if (phaseName == null || phaseName.isBlank()) {
            throw new IllegalArgumentException("Target phase name cannot be empty.");
        }
        TaskPhase phase = store.findPhaseByName(phaseName.trim());
        if (phase == null) {
            throw new IllegalStateException("TaskPhase '" + phaseName.trim() + "' is not configured in DataStore.");
        }
        return phase;
    }

    private void blockIfTerminal(MaintenanceRequest request, TaskPhase currentPhase) {
        if (currentPhase.isTerminal()) {
            throw new IllegalStateException("Operation blocked: Request " + request.getRequestCode()
                    + " is in terminal phase '" + currentPhase.getName() + "'.");
        }
    }
}

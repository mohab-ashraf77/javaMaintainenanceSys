package services;

import models.Employee;
import models.MaintenanceRequest;
import models.RequestType;
import models.TaskPhase;
import models.User;
import store.DataStore;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Service handling employee maintenance request creation, status-guarded
 * modification and cancellation, and request tracking queries.
 */
public class RequestService {
    private static final Pattern REQUEST_CODE_PATTERN = Pattern.compile("^REQ-?(\\d+)$", Pattern.CASE_INSENSITIVE);
    private static final int INITIAL_CODE_BASE = 1000;

    private final DataStore store;

    public RequestService(DataStore store) {
        if (store == null) {
            throw new IllegalArgumentException("DataStore cannot be null.");
        }
        this.store = store;
    }

    // ---- Request Code Generation ----

    /**
     * Generates a unique request code (e.g. REQ-1001) by scanning store.getRequests()
     * for the highest numeric suffix and incrementing by 1.
     */
    public String generateNextRequestCode() {
        int maxSuffix = INITIAL_CODE_BASE;
        for (MaintenanceRequest existing : store.getRequests()) {
            if (existing == null || existing.getRequestCode() == null) {
                continue;
            }
            Matcher matcher = REQUEST_CODE_PATTERN.matcher(existing.getRequestCode().trim());
            if (matcher.matches()) {
                try {
                    int number = Integer.parseInt(matcher.group(1));
                    if (number > maxSuffix) {
                        maxSuffix = number;
                    }
                } catch (NumberFormatException ignored) {
                    // Ignore codes whose numeric part overflows int
                }
            }
        }

        int nextNumber = maxSuffix + 1;
        String candidate = "REQ-" + nextNumber;
        while (store.findRequestByCode(candidate) != null) {
            nextNumber++;
            candidate = "REQ-" + nextNumber;
        }
        return candidate;
    }

    // ---- Request Creation ----

    /**
     * Creates a new MaintenanceRequest for an employee with an auto-generated
     * unique requestCode, initial phase PENDING, and attached RequestType.
     */
    public MaintenanceRequest createRequest(String employeeId, String title, String description,
                                            String location, String requestTypeId) {
        Employee employee = validateEmployee(employeeId);
        String validTitle = requireNonBlank(title, "Request title");
        String validDescription = requireNonBlank(description, "Request description");
        String validLocation = requireNonBlank(location, "Request location");
        RequestType requestType = requireRequestType(requestTypeId);
        TaskPhase pendingPhase = requirePhase(TaskPhase.PENDING);

        String requestCode = generateNextRequestCode();
        MaintenanceRequest request = new MaintenanceRequest(
                requestCode,
                validTitle,
                validDescription,
                validLocation,
                requestType,
                employee.getId(),
                pendingPhase
        );
        store.getRequests().add(request);
        return request;
    }

    public MaintenanceRequest createRequest(String employeeId, String title, String description,
                                            String location, RequestType requestType) {
        if (requestType == null) {
            throw new IllegalArgumentException("RequestType cannot be null.");
        }
        return createRequest(employeeId, title, description, location, requestType.getId());
    }

    // ---- Status-Guarded Modification & Cancellation ----

    /**
     * Updates an employee's own maintenance request if work has not started
     * (blocked in IN_PROGRESS or any terminal phase).
     */
    public MaintenanceRequest updateRequest(String requestCode, String employeeId,
                                            String newTitle, String newDescription,
                                            String newLocation, String newRequestTypeId) {
        MaintenanceRequest request = getModifiableRequest(requestCode, employeeId);

        String validTitle = requireNonBlank(newTitle, "Request title");
        String validDescription = requireNonBlank(newDescription, "Request description");
        String validLocation = requireNonBlank(newLocation, "Request location");
        RequestType newType = requireRequestType(newRequestTypeId);

        request.setTitle(validTitle);
        request.setDescription(validDescription);
        request.setLocation(validLocation);
        request.setRequestType(newType);
        return request;
    }

    /**
     * Cancels an employee's own maintenance request by transitioning it to CANCELED,
     * blocking cancellation once a technician starts work (IN_PROGRESS or terminal phases).
     */
    public void cancelRequest(String requestCode, String employeeId) {
        Employee employee = validateEmployee(employeeId);
        MaintenanceRequest request = getRequestOrThrow(requestCode);
        ensureOwnedByEmployee(request, employee);
        ensureCanModifyOrCancel(request);

        TaskPhase canceledPhase = requirePhase(TaskPhase.CANCELED);
        request.changePhase(canceledPhase, employee.getId());
    }

    // ---- Queries & Tracking Helpers ----

    public List<RequestType> getAvailableRequestTypes() {
        return new ArrayList<>(store.getRequestTypes());
    }

    public List<MaintenanceRequest> getRequestsByEmployee(String employeeId) {
        List<MaintenanceRequest> result = new ArrayList<>();
        if (employeeId == null || employeeId.isBlank()) {
            return result;
        }
        String targetId = employeeId.trim();
        for (MaintenanceRequest request : store.getRequests()) {
            if (request.getCreatedByUserId() != null
                    && request.getCreatedByUserId().equalsIgnoreCase(targetId)) {
                result.add(request);
            }
        }
        return result;
    }

    public List<MaintenanceRequest> getModifiableRequestsByEmployee(String employeeId) {
        List<MaintenanceRequest> result = new ArrayList<>();
        for (MaintenanceRequest request : getRequestsByEmployee(employeeId)) {
            if (canEmployeeModifyOrCancel(request)) {
                result.add(request);
            }
        }
        return result;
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

    public MaintenanceRequest getOwnedRequest(String requestCode, String employeeId) {
        Employee employee = validateEmployee(employeeId);
        MaintenanceRequest request = getRequestOrThrow(requestCode);
        ensureOwnedByEmployee(request, employee);
        return request;
    }

    public MaintenanceRequest getModifiableRequest(String requestCode, String employeeId) {
        MaintenanceRequest request = getOwnedRequest(requestCode, employeeId);
        ensureCanModifyOrCancel(request);
        return request;
    }

    public boolean canEmployeeModifyOrCancel(MaintenanceRequest request) {
        if (request == null || request.getCurrentPhase() == null) {
            return false;
        }
        TaskPhase phase = request.getCurrentPhase();
        if (phase.isTerminal()) {
            return false;
        }
        String phaseName = phase.getName();
        return phaseName != null && !TaskPhase.IN_PROGRESS.equalsIgnoreCase(phaseName.trim());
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

    // ---- Validation Helpers ----

    private Employee validateEmployee(String employeeId) {
        if (employeeId == null || employeeId.isBlank()) {
            throw new IllegalArgumentException("Employee ID cannot be empty.");
        }
        User user = store.findUserById(employeeId.trim());
        if (user == null) {
            throw new IllegalArgumentException("Employee not found: " + employeeId.trim());
        }
        if (!(user instanceof Employee) || !"EMPLOYEE".equalsIgnoreCase(user.getRole())) {
            throw new SecurityException("User " + user.getId() + " does not have EMPLOYEE role.");
        }
        return (Employee) user;
    }

    private void ensureOwnedByEmployee(MaintenanceRequest request, Employee employee) {
        String creatorId = request.getCreatedByUserId();
        if (creatorId == null || !creatorId.equalsIgnoreCase(employee.getId())) {
            throw new SecurityException("Access denied: Request " + request.getRequestCode()
                    + " does not belong to employee " + employee.getId() + ".");
        }
    }

    private void ensureCanModifyOrCancel(MaintenanceRequest request) {
        TaskPhase currentPhase = request.getCurrentPhase();
        if (currentPhase == null) {
            throw new IllegalStateException("Request " + request.getRequestCode() + " has no current phase.");
        }
        if (currentPhase.isTerminal()) {
            throw new IllegalStateException("Operation blocked: Request " + request.getRequestCode()
                    + " is in terminal phase '" + currentPhase.getName() + "'.");
        }
        String phaseName = currentPhase.getName();
        if (phaseName != null && TaskPhase.IN_PROGRESS.equalsIgnoreCase(phaseName.trim())) {
            throw new IllegalStateException("Operation blocked: Request " + request.getRequestCode()
                    + " is already IN_PROGRESS (technician has started work).");
        }
    }

    private RequestType requireRequestType(String requestTypeId) {
        if (requestTypeId == null || requestTypeId.isBlank()) {
            throw new IllegalArgumentException("Request type ID cannot be empty.");
        }
        RequestType type = store.findRequestTypeById(requestTypeId.trim());
        if (type == null) {
            throw new IllegalArgumentException("RequestType not found: " + requestTypeId.trim());
        }
        return type;
    }

    private TaskPhase requirePhase(String phaseName) {
        if (phaseName == null || phaseName.isBlank()) {
            throw new IllegalArgumentException("Phase name cannot be empty.");
        }
        TaskPhase phase = store.findPhaseByName(phaseName.trim());
        if (phase == null) {
            throw new IllegalStateException("TaskPhase '" + phaseName.trim() + "' is not configured in DataStore.");
        }
        return phase;
    }

    private String requireNonBlank(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " cannot be empty.");
        }
        return value.trim();
    }
}

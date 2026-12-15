package services;

import models.Admin;
import models.Employee;
import models.MaintenanceRequest;
import models.RequestType;
import models.Supervisor;
import models.TaskPhase;
import models.Technician;
import models.User;
import store.DataStore;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Service handling Admin CRUD and search for polymorphic User accounts,
 * RequestType entries, and TaskPhase definitions (with protection for core phases
 * and safe toggling of terminal flags).
 */
public class AdminService {
    private static final Pattern ID_SUFFIX_PATTERN = Pattern.compile("^[A-Z]+(\\d+)$", Pattern.CASE_INSENSITIVE);

    private final DataStore store;

    public AdminService(DataStore store) {
        if (store == null) {
            throw new IllegalArgumentException("DataStore cannot be null.");
        }
        this.store = store;
    }

    // =========================================================================
    // Polymorphic User CRUD & Search
    // =========================================================================

    public List<User> getAllUsers() {
        return new ArrayList<>(store.getUsers());
    }

    public List<User> getUsersByRole(String role) {
        List<User> result = new ArrayList<>();
        if (role == null || role.isBlank()) {
            return result;
        }
        String targetRole = role.trim();
        for (User user : store.getUsers()) {
            if (user.getRole() != null && user.getRole().equalsIgnoreCase(targetRole)) {
                result.add(user);
            }
        }
        return result;
    }

    public User getUserOrThrow(String userId) {
        String id = requireNonBlank(userId, "User ID");
        User user = store.findUserById(id);
        if (user == null) {
            throw new IllegalArgumentException("User not found: " + id);
        }
        return user;
    }

    public List<User> searchUsers(String query) {
        if (query == null || query.isBlank()) {
            return getAllUsers();
        }
        String needle = query.trim().toLowerCase();
        List<User> matches = new ArrayList<>();
        for (User user : store.getUsers()) {
            String specialty = (user instanceof Technician tech) ? tech.getSpecialty() : "";
            if (containsIgnoreCase(user.getId(), needle)
                    || containsIgnoreCase(user.getName(), needle)
                    || containsIgnoreCase(user.getEmail(), needle)
                    || containsIgnoreCase(user.getRole(), needle)
                    || containsIgnoreCase(specialty, needle)) {
                matches.add(user);
            }
        }
        return matches;
    }

    public String generateNextUserId() {
        int max = 0;
        for (User user : store.getUsers()) {
            max = Math.max(max, extractNumericSuffix(user.getId()));
        }
        int next = max + 1;
        String candidate = "U" + next;
        while (store.findUserById(candidate) != null) {
            next++;
            candidate = "U" + next;
        }
        return candidate;
    }

    public User createUser(String role, String name, String email, String password, String specialty) {
        return createUser(generateNextUserId(), role, name, email, password, specialty);
    }

    public User createUser(String id, String role, String name, String email, String password, String specialty) {
        String validId = requireNonBlank(id, "User ID");
        if (store.findUserById(validId) != null) {
            throw new IllegalArgumentException("User ID already exists: " + validId);
        }

        String validRole = requireNonBlank(role, "Role").toUpperCase();
        String validName = requireNonBlank(name, "Name");
        String validEmail = validateEmail(email);
        String validPassword = requireNonBlank(password, "Password");
        ensureUniqueEmail(validEmail, null);

        User created = switch (validRole) {
            case "ADMIN" -> new Admin(validId, validName, validEmail, validPassword);
            case "EMPLOYEE" -> new Employee(validId, validName, validEmail, validPassword);
            case "SUPERVISOR" -> new Supervisor(validId, validName, validEmail, validPassword);
            case "TECHNICIAN" -> new Technician(
                    validId,
                    validName,
                    validEmail,
                    validPassword,
                    requireNonBlank(specialty, "Technician specialty")
            );
            default -> throw new IllegalArgumentException(
                    "Unsupported role '" + validRole + "'. Expected EMPLOYEE, SUPERVISOR, TECHNICIAN, or ADMIN.");
        };

        store.getUsers().add(created);
        return created;
    }

    public User updateUser(String userId, String newName, String newEmail, String newPassword, String newSpecialty) {
        User user = getUserOrThrow(userId);
        String validName = requireNonBlank(newName, "Name");
        String validEmail = validateEmail(newEmail);
        String validPassword = requireNonBlank(newPassword, "Password");
        ensureUniqueEmail(validEmail, user.getId());

        user.setName(validName);
        user.setEmail(validEmail);
        user.setPassword(validPassword);
        if (user instanceof Technician tech) {
            tech.setSpecialty(requireNonBlank(newSpecialty, "Technician specialty"));
        }
        return user;
    }

    public void deleteUser(String userId) {
        deleteUser(userId, null);
    }

    public void deleteUser(String userId, String actingAdminId) {
        User user = getUserOrThrow(userId);
        if (actingAdminId != null && !actingAdminId.isBlank()
                && user.getId().equalsIgnoreCase(actingAdminId.trim())) {
            throw new IllegalStateException("Cannot delete the currently logged-in Admin account.");
        }
        store.getUsers().remove(user);
    }

    // =========================================================================
    // RequestType Management (CRUD & Search)
    // =========================================================================

    public List<RequestType> getAllRequestTypes() {
        return new ArrayList<>(store.getRequestTypes());
    }

    public RequestType getRequestTypeOrThrow(String id) {
        String validId = requireNonBlank(id, "RequestType ID");
        RequestType rt = store.findRequestTypeById(validId);
        if (rt == null) {
            throw new IllegalArgumentException("RequestType not found: " + validId);
        }
        return rt;
    }

    public List<RequestType> searchRequestTypes(String query) {
        if (query == null || query.isBlank()) {
            return getAllRequestTypes();
        }
        String needle = query.trim().toLowerCase();
        List<RequestType> matches = new ArrayList<>();
        for (RequestType rt : store.getRequestTypes()) {
            if (containsIgnoreCase(rt.getId(), needle)
                    || containsIgnoreCase(rt.getName(), needle)
                    || containsIgnoreCase(rt.getDescription(), needle)) {
                matches.add(rt);
            }
        }
        return matches;
    }

    public String generateNextRequestTypeId() {
        int max = 0;
        for (RequestType rt : store.getRequestTypes()) {
            max = Math.max(max, extractNumericSuffix(rt.getId()));
        }
        int next = max + 1;
        String candidate = "RT" + next;
        while (store.findRequestTypeById(candidate) != null) {
            next++;
            candidate = "RT" + next;
        }
        return candidate;
    }

    public RequestType createRequestType(String name, String description) {
        return createRequestType(generateNextRequestTypeId(), name, description);
    }

    public RequestType createRequestType(String id, String name, String description) {
        String validId = requireNonBlank(id, "RequestType ID");
        if (store.findRequestTypeById(validId) != null) {
            throw new IllegalArgumentException("RequestType ID already exists: " + validId);
        }
        String validName = requireNonBlank(name, "RequestType name");
        String validDesc = requireNonBlank(description, "RequestType description");
        ensureUniqueRequestTypeName(validName, null);

        RequestType created = new RequestType(validId, validName, validDesc);
        store.getRequestTypes().add(created);
        return created;
    }

    public RequestType updateRequestType(String id, String newName, String newDescription) {
        RequestType rt = getRequestTypeOrThrow(id);
        String validName = requireNonBlank(newName, "RequestType name");
        String validDesc = requireNonBlank(newDescription, "RequestType description");
        ensureUniqueRequestTypeName(validName, rt.getId());

        rt.setName(validName);
        rt.setDescription(validDesc);
        return rt;
    }

    public void deleteRequestType(String id) {
        RequestType rt = getRequestTypeOrThrow(id);
        for (MaintenanceRequest request : store.getRequests()) {
            if (request.getRequestType() != null
                    && request.getRequestType().getId().equalsIgnoreCase(rt.getId())) {
                throw new IllegalStateException("Cannot delete RequestType '" + rt.getName()
                        + "' because it is referenced by request " + request.getRequestCode() + ".");
            }
        }
        store.getRequestTypes().remove(rt);
    }

    // =========================================================================
    // TaskPhase Management (CRUD, Search, Core Protection & Safe Terminal Toggle)
    // =========================================================================

    public List<TaskPhase> getAllTaskPhases() {
        return new ArrayList<>(store.getTaskPhases());
    }

    public TaskPhase getTaskPhaseOrThrow(String id) {
        String validId = requireNonBlank(id, "TaskPhase ID");
        for (TaskPhase tp : store.getTaskPhases()) {
            if (tp.getId().equalsIgnoreCase(validId)) {
                return tp;
            }
        }
        throw new IllegalArgumentException("TaskPhase not found: " + validId);
    }

    public TaskPhase findTaskPhaseByName(String name) {
        if (name == null || name.isBlank()) {
            return null;
        }
        return store.findPhaseByName(name.trim());
    }

    public List<TaskPhase> searchTaskPhases(String query) {
        if (query == null || query.isBlank()) {
            return getAllTaskPhases();
        }
        String needle = query.trim().toLowerCase();
        List<TaskPhase> matches = new ArrayList<>();
        for (TaskPhase tp : store.getTaskPhases()) {
            String terminalLabel = tp.isTerminal() ? "terminal" : "active";
            if (containsIgnoreCase(tp.getId(), needle)
                    || containsIgnoreCase(tp.getName(), needle)
                    || terminalLabel.contains(needle)) {
                matches.add(tp);
            }
        }
        return matches;
    }

    public String generateNextTaskPhaseId() {
        int max = 0;
        for (TaskPhase tp : store.getTaskPhases()) {
            max = Math.max(max, extractNumericSuffix(tp.getId()));
        }
        int next = max + 1;
        String candidate = "TP" + next;
        while (hasPhaseId(candidate)) {
            next++;
            candidate = "TP" + next;
        }
        return candidate;
    }

    public TaskPhase createTaskPhase(String name, boolean terminal) {
        return createTaskPhase(generateNextTaskPhaseId(), name, terminal);
    }

    public TaskPhase createTaskPhase(String id, String name, boolean terminal) {
        String validId = requireNonBlank(id, "TaskPhase ID");
        if (hasPhaseId(validId)) {
            throw new IllegalArgumentException("TaskPhase ID already exists: " + validId);
        }
        String validName = requireNonBlank(name, "TaskPhase name").toUpperCase();
        if (store.findPhaseByName(validName) != null) {
            throw new IllegalArgumentException("TaskPhase already exists: " + validName);
        }

        TaskPhase created = new TaskPhase(validId, validName, terminal);
        store.getTaskPhases().add(created);
        return created;
    }

    public TaskPhase updateTaskPhase(String id, String newName, boolean terminal) {
        TaskPhase phase = getTaskPhaseOrThrow(id);
        String validNewName = requireNonBlank(newName, "TaskPhase name").toUpperCase();

        if (TaskPhase.isCorePhaseName(phase.getName())) {
            if (!phase.getName().equalsIgnoreCase(validNewName)) {
                throw new IllegalStateException("Core phase '" + phase.getName()
                        + "' is protected and cannot be renamed.");
            }
            if (phase.isTerminal() != terminal) {
                throw new IllegalStateException("Core phase '" + phase.getName()
                        + "' is protected and its isTerminal flag cannot be changed.");
            }
            return phase;
        }

        if (TaskPhase.isCorePhaseName(validNewName)) {
            throw new IllegalArgumentException("Cannot rename custom phase to reserved core phase name: " + validNewName);
        }

        TaskPhase conflict = store.findPhaseByName(validNewName);
        if (conflict != null && !conflict.getId().equalsIgnoreCase(phase.getId())) {
            throw new IllegalArgumentException("Another TaskPhase already uses name: " + validNewName);
        }

        if (phase.isTerminal() != terminal) {
            ensureSafeTerminalChange(phase);
        }

        phase.setName(validNewName);
        phase.setTerminal(terminal);
        return phase;
    }

    public TaskPhase setTaskPhaseTerminal(String id, boolean terminal) {
        TaskPhase phase = getTaskPhaseOrThrow(id);
        if (phase.isTerminal() == terminal) {
            return phase;
        }
        if (TaskPhase.isCorePhaseName(phase.getName())) {
            throw new IllegalStateException("Core phase '" + phase.getName()
                    + "' is protected and its isTerminal flag cannot be toggled.");
        }
        ensureSafeTerminalChange(phase);
        phase.setTerminal(terminal);
        return phase;
    }

    public TaskPhase toggleTaskPhaseTerminal(String id) {
        TaskPhase phase = getTaskPhaseOrThrow(id);
        return setTaskPhaseTerminal(phase.getId(), !phase.isTerminal());
    }

    public void deleteTaskPhase(String id) {
        TaskPhase phase = getTaskPhaseOrThrow(id);
        if (TaskPhase.isCorePhaseName(phase.getName())) {
            throw new IllegalStateException("Core phase '" + phase.getName()
                    + "' is protected and cannot be deleted.");
        }
        for (MaintenanceRequest request : store.getRequests()) {
            if (request.getCurrentPhase() != null
                    && request.getCurrentPhase().getId().equalsIgnoreCase(phase.getId())) {
                throw new IllegalStateException("Cannot delete TaskPhase '" + phase.getName()
                        + "' because request " + request.getRequestCode() + " is currently in this phase.");
            }
        }
        store.getTaskPhases().remove(phase);
    }

    // =========================================================================
    // Validation Helpers
    // =========================================================================

    private void ensureSafeTerminalChange(TaskPhase phase) {
        for (MaintenanceRequest request : store.getRequests()) {
            if (request.getCurrentPhase() != null
                    && request.getCurrentPhase().getId().equalsIgnoreCase(phase.getId())) {
                throw new IllegalStateException("Cannot change isTerminal on TaskPhase '" + phase.getName()
                        + "' while request " + request.getRequestCode() + " is currently in this phase.");
            }
        }
    }

    private boolean hasPhaseId(String id) {
        for (TaskPhase tp : store.getTaskPhases()) {
            if (tp.getId().equalsIgnoreCase(id)) {
                return true;
            }
        }
        return false;
    }

    private void ensureUniqueEmail(String email, String excludeUserId) {
        for (User user : store.getUsers()) {
            if (excludeUserId != null && user.getId().equalsIgnoreCase(excludeUserId)) {
                continue;
            }
            if (user.getEmail() != null && user.getEmail().equalsIgnoreCase(email)) {
                throw new IllegalArgumentException("Email is already in use: " + email);
            }
        }
    }

    private void ensureUniqueRequestTypeName(String name, String excludeTypeId) {
        for (RequestType rt : store.getRequestTypes()) {
            if (excludeTypeId != null && rt.getId().equalsIgnoreCase(excludeTypeId)) {
                continue;
            }
            if (rt.getName() != null && rt.getName().equalsIgnoreCase(name)) {
                throw new IllegalArgumentException("RequestType name already exists: " + name);
            }
        }
    }

    private String validateEmail(String email) {
        String valid = requireNonBlank(email, "Email");
        if (!valid.contains("@") || valid.startsWith("@") || valid.endsWith("@")) {
            throw new IllegalArgumentException("Invalid email format: " + valid);
        }
        return valid;
    }

    private String requireNonBlank(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " cannot be empty.");
        }
        return value.trim();
    }

    private boolean containsIgnoreCase(String value, String needle) {
        return value != null && value.toLowerCase().contains(needle);
    }

    private int extractNumericSuffix(String id) {
        if (id == null) {
            return 0;
        }
        Matcher matcher = ID_SUFFIX_PATTERN.matcher(id.trim());
        if (matcher.matches()) {
            try {
                return Integer.parseInt(matcher.group(1));
            } catch (NumberFormatException ignored) {
                return 0;
            }
        }
        return 0;
    }
}

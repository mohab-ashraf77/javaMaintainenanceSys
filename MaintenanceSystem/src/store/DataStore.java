package store;

import models.*;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

public class DataStore implements Serializable {
    private static final long serialVersionUID = 1L;

    private final List<User> users = new ArrayList<>();
    private final List<RequestType> requestTypes = new ArrayList<>();
    private final List<TaskPhase> taskPhases = new ArrayList<>();
    private final List<MaintenanceRequest> requests = new ArrayList<>();

    public List<User> getUsers() { return users; }
    public List<RequestType> getRequestTypes() { return requestTypes; }
    public List<TaskPhase> getTaskPhases() { return taskPhases; }
    public List<MaintenanceRequest> getRequests() { return requests; }

    public User findUserById(String id) {
        for (User u : users) {
            if (u.getId().equalsIgnoreCase(id)) return u;
        }
        return null;
    }

    public RequestType findRequestTypeById(String id) {
        for (RequestType rt : requestTypes) {
            if (rt.getId().equalsIgnoreCase(id)) return rt;
        }
        return null;
    }

    public TaskPhase findPhaseByName(String name) {
        for (TaskPhase tp : taskPhases) {
            if (tp.getName().equalsIgnoreCase(name)) return tp;
        }
        return null;
    }

    public MaintenanceRequest findRequestByCode(String code) {
        for (MaintenanceRequest r : requests) {
            if (r.getRequestCode().equalsIgnoreCase(code)) return r;
        }
        return null;
    }

    /**
     * Replaces all collections in this DataStore with the contents of another DataStore.
     * Useful when deserializing into an existing shared DataStore reference.
     */
    public void copyFrom(DataStore other) {
        if (other == null) return;
        this.users.clear();
        this.users.addAll(other.users);
        this.requestTypes.clear();
        this.requestTypes.addAll(other.requestTypes);
        this.taskPhases.clear();
        this.taskPhases.addAll(other.taskPhases);
        this.requests.clear();
        this.requests.addAll(other.requests);
    }
}

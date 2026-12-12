package services;

import store.DataStore;
import models.*;
import java.util.ArrayList;
import java.util.List;

public class ReportService {
    private final DataStore store;

    public ReportService(DataStore store) {
        this.store = store;
    }
    public List<String[]> getRequestReport() {

        List<String[]> rows = new ArrayList<>();
        List<MaintenanceRequest> requests = store.getRequests();
        for (MaintenanceRequest request : requests) {
            String type =request.getRequestType() !=null
                    ? request.getRequestType().getName()
                    :"unknown";
            User employee =store.findUserById(request.getCreatedByUserId());
            String employeeName =employee !=null
                    ? employee.getName()
                    :"Unknown";
            User technician =store.findUserById(request.getAssignedTechnicianId());
            String technicianName =technician !=null
                    ? technician.getName()
                    :"Unassigned";
            String status =request.getCurrentPhase() !=null
                    ? request.getCurrentPhase().getName()
                    :"Unknown";
            rows.add(new String[]{
                request.getRequestCode(),
                request.getTitle(),
                type,
                employeeName,technicianName,
                status,
                request.getCreationDate().toString()
            });
        }
        return rows;
    }
}
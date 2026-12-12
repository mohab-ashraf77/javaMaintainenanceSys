package services;

import store.DataStore;
import models.*;

public class DataSeeder {
    public void seed(DataStore store) {
        store.getTaskPhases().add(new TaskPhase("TP1", TaskPhase.PENDING, false));
        store.getTaskPhases().add(new TaskPhase("TP2", TaskPhase.ASSIGNED, false));
        store.getTaskPhases().add(new TaskPhase("TP3", TaskPhase.IN_PROGRESS, false));
        store.getTaskPhases().add(new TaskPhase("TP4", TaskPhase.COMPLETED, true));
        store.getTaskPhases().add(new TaskPhase("TP5", TaskPhase.CANCELED, true));

        store.getRequestTypes().add(new RequestType("RT1", "Electrical", "Electrical maintenance"));
        store.getRequestTypes().add(new RequestType("RT2", "Plumbing", "Plumbing maintenance"));
        store.getRequestTypes().add(new RequestType("RT3", "IT","Computer and network maintenance"));

        store.getUsers().add(new Admin("U1", "Ahmed Admin","admin@test.com", "admin123"));
        store.getUsers().add(new Employee("U2", "Sara Employee","employee@test.com", "emp123"));
        store.getUsers().add(new Supervisor("U3", "Omar Supervisor","supervisor@test.com", "sup123"));
        store.getUsers().add(new Technician("U4", "Ali Technician","ali@test.com", "tech123","Electrical"));
        store.getUsers().add(new Technician("U5", "Mohamed Technician","mohamed@test.com", "tech123","Plumbing"));
        store.getUsers().add(new Technician("U6", "Mostafa Technician","mostafa@test.com", "tech123","IT"));
             
        RequestType electrical = store.findRequestTypeById("RT1");
        RequestType plumbing = store.findRequestTypeById("RT2");
        RequestType it = store.findRequestTypeById("RT3");
        TaskPhase pending = store.findPhaseByName(TaskPhase.PENDING);
        TaskPhase assigned = store.findPhaseByName(TaskPhase.ASSIGNED);
        TaskPhase inProgress = store.findPhaseByName(TaskPhase.IN_PROGRESS);
        TaskPhase completed = store.findPhaseByName(TaskPhase.COMPLETED);

        MaintenanceRequest request1 = new MaintenanceRequest("REQ-1001", "Broken Light", "Light is not working", "Room 101", electrical, "U2",pending);
        store.getRequests().add(request1);
        MaintenanceRequest request2 = new MaintenanceRequest("REQ-1002", "Water Leakage", "Water leaking from pipe", "Bathroom 2", plumbing, "U2", pending);
        request2.setAssignedTechnicianId("U5");
        request2.changePhase(assigned, "U3");
        store.getRequests().add(request2);
        MaintenanceRequest request3 = new MaintenanceRequest("REQ-1003", "Computer Problem", "Computer does not start", "Office 3", it, "U2", pending);
        request3.setAssignedTechnicianId("U6");
        request3.changePhase(assigned, "U3");
        request3.changePhase(inProgress, "U6");
        request3.addWorkLog(new WorkLog("U6", 2.0, "Repaired computer power supply"));
        request3.changePhase(completed, "U6");
        store.getRequests().add(request3);
    }
}

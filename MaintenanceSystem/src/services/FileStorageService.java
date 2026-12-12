package services;
import store.DataStore;
import models.*;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;

public class FileStorageService {

    private static final String FILE_NAME = "data.txt";
    private void writeRecord(BufferedWriter writer, String type, String... values) 
            throws IOException {
        
        writer.write(type);
        for (String value : values) {
            writer.write("|");
            writer.write(value == null ? "" : value);
        }

        writer.newLine();
    }
    
    public void save(DataStore store) {

        try (BufferedWriter writer = new BufferedWriter(new FileWriter(FILE_NAME))) {
            
            for (User user : store.getUsers()){
                String specialty = "";
                if(user instanceof Technician){
                    specialty = ((Technician) user).getSpecialty();
                }
                writeRecord(writer, "USER", user.getRole(), user.getId(), user.getName(), user.getEmail(), user.getPassword(), specialty);
            }

            
            for (RequestType type : store.getRequestTypes()) {
                writeRecord(writer, "TYPE", type.getId(), type.getName(), type.getDescription());
            }


            for (TaskPhase phase : store.getTaskPhases()){
                writeRecord(writer, "PHASE", phase.getId(), phase.getName(), String.valueOf(phase.isTerminal()));
            }


            for (MaintenanceRequest request : store.getRequests()){
                String technicianId = request.getAssignedTechnicianId();
                if (technicianId == null) {
                    technicianId = "";
                }
                writeRecord(writer, "REQUEST", request.getRequestCode(), request.getTitle(), request.getDescription(), request.getLocation(), request.getRequestType().getId(), request.getCreatedByUserId(), technicianId, request.getCurrentPhase().getName());
                for (StatusHistory history : request.getStatusHistory()) {
                    writeRecord(writer, "HISTORY", request.getRequestCode(), history.getOldPhase(), history.getNewPhase(), history.getChangedByUserId());
                }
                for (WorkLog log : request.getWorkLogs()) {
                    writeRecord(writer, "WORKLOG", request.getRequestCode(), log.getTechnicianId(),String.valueOf(log.getHoursSpent()), log.getWorkDescription());
                }
            }

            System.out.println("Data saved successfully.");
        } 
        
        
        catch (IOException e) {

            System.out.println(
                "Failed to save data: " + e.getMessage()
            );
        }
    }



    public DataStore load() {

        DataStore store = new DataStore();

        try {
            try (BufferedReader reader = new BufferedReader(new FileReader(FILE_NAME))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    String[] data = line.split("\\|", -1);
                    if (data.length == 0) {
                        continue;
                    }
                    switch (data[0]) {
                        case "USER":
                            if (data.length < 7) {
                                continue;
                            }
                            User user = null;
                            switch (data[1]) {
                                case "ADMIN":
                                    user = new Admin(data[2], data[3], data[4], data[5]);
                                    break;
                                case "EMPLOYEE":
                                    user = new Employee(data[2], data[3], data[4], data[5]);
                                    break;
                                case "SUPERVISOR":
                                    user = new Supervisor(data[2], data[3], data[4], data[5]);
                                    break;
                                case "TECHNICIAN":
                                    user = new Technician(data[2], data[3], data[4], data[5], data[6]);
                                    break;
                            }
                            if (user != null) {
                                store.getUsers().add(user);
                            }
                            break;
                        case "TYPE":
                            if (data.length < 4) {
                                continue;
                            }
                            store.getRequestTypes().add(
                                new RequestType(data[1], data[2], data[3])
                            );
                            break;
                        case "PHASE":
                            if (data.length < 4) {
                                continue;
                            }
                            store.getTaskPhases().add(
                                new TaskPhase(data[1], data[2], Boolean.parseBoolean(data[3]))
                            );
                            break;
                    }
                }
            }

            try (BufferedReader reader = new BufferedReader(new FileReader(FILE_NAME))) {
                String line;
                while ((line = reader.readLine())!= null) {
                    String[] data = line.split("\\|", -1);
                    if (data.length < 9 || !data[0].equals("REQUEST")) {
                        continue;
                    }
                    RequestType type = store.findRequestTypeById(data[5]);
                    if (type == null) {
                        continue;
                    }
                    String initialPhaseName = data[8];
                    try (BufferedReader historyReader = new BufferedReader(new FileReader(FILE_NAME))) {
                        String historyLine;
                        while ((historyLine = historyReader.readLine()) != null) {
                            String[] history = historyLine.split("\\|", -1);
                            if (history.length >= 5 && history[0].equals("HISTORY") && history[1].equals(data[1])) {
                                initialPhaseName = history[3];
                                break;
                            }
                        }
                    }
                    TaskPhase initialPhase = store.findPhaseByName(initialPhaseName);
                    if (initialPhase == null) {
                        continue;
                    }
                    MaintenanceRequest request = new MaintenanceRequest(data[1], data[2], data[3], data[4], type, data[6], initialPhase);
                    if (!data[7].isEmpty()) {
                        request.setAssignedTechnicianId(data[7]);
                    }
                    boolean firstHistory = true;

                    try (BufferedReader historyReader = new BufferedReader(new FileReader(FILE_NAME))) {
                        String historyLine;
                        while ((historyLine = historyReader.readLine()) != null) {
                            String[] history = historyLine.split("\\|", -1);
                            if (history.length < 5 || !history[0].equals("HISTORY") || !history[1].equals(data[1])) {
                                continue;
                            }
                            if (firstHistory) {
                                firstHistory = false;
                                continue;
                            }
                            TaskPhase nextPhase = store.findPhaseByName(history[3]);
                            if (nextPhase != null) {
                                request.changePhase(nextPhase, history[4]);
                            }
                        }
                    }

                    store.getRequests().add(request);
                }
            }

            try (BufferedReader reader = new BufferedReader(new FileReader(FILE_NAME))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    String[] data = line.split("\\|", -1);
                    if (data.length < 5 || !data[0].equals("WORKLOG")) {
                        continue;
                    }
                    MaintenanceRequest request =
                        store.findRequestByCode(data[1]);
                    if (request != null) {
                        WorkLog log = new WorkLog(
                            data[2],
                            Double.parseDouble(data[3]),
                            data[4]
                        );
                        request.addWorkLog(log);
                    }
                }
            }
            return store;
        }
        catch (IOException | RuntimeException e) {
            System.out.println("Failed to load data: " + e.getMessage());
            return null;
        }
    }
    public boolean load(DataStore targetStore) {

        DataStore loadedStore = load();

        if (loadedStore == null) {
            return false;
        }
        targetStore.copyFrom(loadedStore);
        return true;
    }
}

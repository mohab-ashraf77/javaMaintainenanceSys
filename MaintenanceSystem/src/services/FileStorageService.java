package services;

import models.*;
import store.DataStore;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

public class FileStorageService {

    private static final String DEFAULT_FILE_NAME = "data.txt";
    private final String fileName;

    public FileStorageService() {
        this(DEFAULT_FILE_NAME);
    }

    public FileStorageService(String fileName) {
        this.fileName = (fileName == null || fileName.isBlank()) ? DEFAULT_FILE_NAME : fileName.trim();
    }

    // =========================================================================
    // Escaping & Record Parsing Helpers
    // =========================================================================

    public static String escape(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);
            switch (ch) {
                case '\\' -> sb.append("\\\\");
                case '|' -> sb.append("\\|");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                default -> sb.append(ch);
            }
        }
        return sb.toString();
    }

    public static String unescape(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);
            if (ch == '\\' && i + 1 < value.length()) {
                char next = value.charAt(i + 1);
                switch (next) {
                    case '\\' -> {
                        sb.append('\\');
                        i++;
                    }
                    case '|' -> {
                        sb.append('|');
                        i++;
                    }
                    case 'n' -> {
                        sb.append('\n');
                        i++;
                    }
                    case 'r' -> {
                        sb.append('\r');
                        i++;
                    }
                    default -> sb.append(ch);
                }
            } else {
                sb.append(ch);
            }
        }
        return sb.toString();
    }

    public static String[] splitEscapedRecord(String line) {
        if (line == null) {
            return new String[0];
        }
        List<String> fields = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean escaped = false;

        for (int i = 0; i < line.length(); i++) {
            char ch = line.charAt(i);
            if (escaped) {
                current.append(ch);
                escaped = false;
            } else if (ch == '\\') {
                current.append(ch);
                escaped = true;
            } else if (ch == '|') {
                fields.add(unescape(current.toString()));
                current.setLength(0);
            } else {
                current.append(ch);
            }
        }
        fields.add(unescape(current.toString()));
        return fields.toArray(new String[0]);
    }

    private void writeRecord(BufferedWriter writer, String type, String... values) throws IOException {
        writer.write(type);
        for (String value : values) {
            writer.write("|");
            writer.write(escape(value));
        }
        writer.newLine();
    }



    public void save(DataStore store) {
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(fileName))) {
            for (User user : store.getUsers()) {
                String specialty = (user instanceof Technician tech) ? tech.getSpecialty() : "";
                writeRecord(writer, "USER", user.getRole(), user.getId(), user.getName(),
                        user.getEmail(), user.getPassword(), specialty);
            }

            for (RequestType type : store.getRequestTypes()) {
                writeRecord(writer, "TYPE", type.getId(), type.getName(), type.getDescription());
            }

            for (TaskPhase phase : store.getTaskPhases()) {
                writeRecord(writer, "PHASE", phase.getId(), phase.getName(), String.valueOf(phase.isTerminal()));
            }

            for (MaintenanceRequest request : store.getRequests()) {
                String technicianId = request.getAssignedTechnicianId() == null ? "" : request.getAssignedTechnicianId();
                String typeId = request.getRequestType() != null ? request.getRequestType().getId() : "";
                String phaseName = request.getCurrentPhase() != null ? request.getCurrentPhase().getName() : TaskPhase.PENDING;
                String creationDateIso = request.getCreationDate() != null ? request.getCreationDate().toString() : LocalDate.now().toString();

                writeRecord(writer, "REQUEST",
                        request.getRequestCode(),
                        request.getTitle(),
                        request.getDescription(),
                        request.getLocation(),
                        typeId,
                        request.getCreatedByUserId(),
                        technicianId,
                        phaseName,
                        creationDateIso);

                for (StatusHistory history : request.getStatusHistory()) {
                    String timestampIso = history.getTimestamp() != null
                            ? history.getTimestamp().toString()
                            : LocalDateTime.now().toString();
                    String note = history.getNote() != null ? history.getNote() : "";
                    writeRecord(writer, "HISTORY",
                            request.getRequestCode(),
                            history.getOldPhase(),
                            history.getNewPhase(),
                            history.getChangedByUserId(),
                            timestampIso,
                            note);
                }

                for (WorkLog log : request.getWorkLogs()) {
                    String logDateIso = log.getLogDate() != null
                            ? log.getLogDate().toString()
                            : LocalDateTime.now().toString();
                    writeRecord(writer, "WORKLOG",
                            request.getRequestCode(),
                            log.getTechnicianId(),
                            String.valueOf(log.getHoursSpent()),
                            log.getWorkDescription(),
                            logDateIso);
                }
            }

            System.out.println("Data saved successfully.");
        } catch (IOException e) {
            System.out.println("Failed to save data: " + e.getMessage());
        }
    }

    public DataStore load() {
        DataStore store = new DataStore();
        List<String[]> requestRows = new ArrayList<>();
        List<String[]> historyRows = new ArrayList<>();
        List<String[]> workLogRows = new ArrayList<>();

        try (BufferedReader reader = new BufferedReader(new FileReader(fileName))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isBlank()) {
                    continue;
                }
                String[] data = splitEscapedRecord(line);
                if (data.length == 0) {
                    continue;
                }
                switch (data[0]) {
                    case "USER" -> {
                        if (data.length < 7) continue;
                        User user = switch (data[1]) {
                            case "ADMIN" -> new Admin(data[2], data[3], data[4], data[5]);
                            case "EMPLOYEE" -> new Employee(data[2], data[3], data[4], data[5]);
                            case "SUPERVISOR" -> new Supervisor(data[2], data[3], data[4], data[5]);
                            case "TECHNICIAN" -> new Technician(data[2], data[3], data[4], data[5], data[6]);
                            default -> null;
                        };
                        if (user != null) {
                            store.getUsers().add(user);
                        }
                    }
                    case "TYPE" -> {
                        if (data.length < 4) continue;
                        store.getRequestTypes().add(new RequestType(data[1], data[2], data[3]));
                    }
                    case "PHASE" -> {
                        if (data.length < 4) continue;
                        store.getTaskPhases().add(new TaskPhase(data[1], data[2], Boolean.parseBoolean(data[3])));
                    }
                    case "REQUEST" -> {
                        if (data.length >= 9) {
                            requestRows.add(data);
                        }
                    }
                    case "HISTORY" -> {
                        if (data.length < 5) continue;
                        historyRows.add(data);
                    }
                    case "WORKLOG" -> {
                        if (data.length < 5) continue;
                        workLogRows.add(data);
                    }
                    default -> {
                        // Ignore unknown record types
                    }
                }
            }

            for (String[] data : requestRows) {
                RequestType type = store.findRequestTypeById(data[5]);
                if (type == null) {
                    continue;
                }
                String codeKey = data[1].toUpperCase();
                List<StatusHistory> historyList = new ArrayList<>();
                for (String[] row : historyRows) {
                    if (row[1].toUpperCase().equals(codeKey)) {
                        LocalDateTime timestamp = (row.length >= 6)
                                ? parseDateTimeOrNow(row[5])
                                : LocalDateTime.now();
                        String note = (row.length >= 7) ? row[6] : "";
                        historyList.add(new StatusHistory(row[2], row[3], row[4], timestamp, note));
                    }
                }
                TaskPhase currentPhase = store.findPhaseByName(data[8]);
                if (currentPhase == null && !historyList.isEmpty()) {
                    currentPhase = store.findPhaseByName(historyList.get(historyList.size() - 1).getNewPhase());
                }
                if (currentPhase == null) {
                    continue;
                }

                LocalDate creationDate = (data.length >= 10)
                        ? parseDateOrNow(data[9])
                        : LocalDate.now();

                MaintenanceRequest request = MaintenanceRequest.reconstitute(
                        data[1],
                        data[2],
                        data[3],
                        data[4],
                        type,
                        data[6],
                        currentPhase,
                        creationDate,
                        historyList
                );
                if (!data[7].isEmpty()) {
                    request.setAssignedTechnicianId(data[7]);
                }

                for (String[] row : workLogRows) {
                    if (row[1].toUpperCase().equals(codeKey)) {
                        double hours = Double.parseDouble(row[3]);
                        LocalDateTime logDate = (row.length >= 6)
                                ? parseDateTimeOrNow(row[5])
                                : LocalDateTime.now();
                        request.addWorkLog(new WorkLog(row[2], hours, row[4], logDate));
                    }
                }
                store.getRequests().add(request);
            }

            return store;
        } catch (IOException | RuntimeException e) {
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

    private static LocalDate parseDateOrNow(String raw) {
        if (raw == null || raw.isBlank()) {
            return LocalDate.now();
        }
        try {
            return LocalDate.parse(raw.trim());
        } catch (DateTimeParseException e) {
            return LocalDate.now();
        }
    }

    private static LocalDateTime parseDateTimeOrNow(String raw) {
        if (raw == null || raw.isBlank()) {
            return LocalDateTime.now();
        }
        try {
            return LocalDateTime.parse(raw.trim());
        } catch (DateTimeParseException e) {
            return LocalDateTime.now();
        }
    }
}
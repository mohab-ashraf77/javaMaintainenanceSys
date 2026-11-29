package models;

import java.io.Serializable;

public class RequestType implements Serializable {
    private static final long serialVersionUID = 1L;

    private final String id;
    private String name;
    private String description;

    public RequestType(String id, String name, String description) {
        this.id = id;
        this.name = name;
        this.description = description;
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    @Override
    public String toString() {
        return id + " - " + name + " (" + description + ")";
    }
}

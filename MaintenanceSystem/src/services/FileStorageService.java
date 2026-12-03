package services;

import store.DataStore;

public class FileStorageService {

    public void save(DataStore store) {
        // TODO (Maram): Serialize store to data.ser
    }

    public DataStore load() {
        // TODO (Maram): Deserialize DataStore from data.ser (return null if missing/unreadable)
        return null;
    }

    public boolean load(DataStore targetStore) {
        // TODO (Maram): Load from data.ser and populate targetStore via targetStore.copyFrom(loaded)
        return false;
    }
}

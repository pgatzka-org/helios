package io.github.pgatzka.helios.exception;

public class TableNotFoundException extends EntityNotFoundException {

    public TableNotFoundException(String message) {
        super(message);
    }

    public TableNotFoundException(long schemaInfoId, String name) {
        this("Could not find table with name '" + name + "' from schemaInfo with id '" + schemaInfoId + "'");
    }
}

package io.github.pgatzka.helios.exception;

public class SchemaNotFoundException extends EntityNotFoundException {

    public SchemaNotFoundException(String message) {
        super(message);
    }

    public SchemaNotFoundException(long infoSourceId, String name) {
        this("Could not find schema with name '" + name + "' from infoSource with id '" + infoSourceId + "'");
    }
}

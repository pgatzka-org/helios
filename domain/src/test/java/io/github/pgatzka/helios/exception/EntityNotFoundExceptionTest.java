package io.github.pgatzka.helios.exception;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class EntityNotFoundExceptionTest {

    @Test
    void schemaNotFoundDescribesTheMissingSchema() {
        assertThat(new SchemaNotFoundException(7, "sales"))
                .hasMessage("Could not find schema with name 'sales' from infoSource with id '7'");
    }

    @Test
    void schemaNotFoundKeepsCustomMessage() {
        assertThat(new SchemaNotFoundException("custom")).hasMessage("custom");
    }

    @Test
    void tableNotFoundDescribesTheMissingTable() {
        assertThat(new TableNotFoundException(11, "customer"))
                .hasMessage("Could not find table with name 'customer' from schemaInfo with id '11'");
    }

    @Test
    void tableNotFoundKeepsCustomMessage() {
        assertThat(new TableNotFoundException("custom")).hasMessage("custom");
    }

    /** Callers are meant to be able to handle every domain failure, or every missing entity, in one place. */
    @Test
    void notFoundExceptionsAreUncheckedDomainExceptions() {
        assertThat(new SchemaNotFoundException(7, "sales"))
                .isInstanceOf(EntityNotFoundException.class)
                .isInstanceOf(DomainException.class)
                .isInstanceOf(RuntimeException.class);
        assertThat(new TableNotFoundException(11, "customer"))
                .isInstanceOf(EntityNotFoundException.class)
                .isInstanceOf(DomainException.class)
                .isInstanceOf(RuntimeException.class);
        assertThat(new EntityNotFoundException("missing"))
                .isInstanceOf(DomainException.class)
                .hasMessage("missing");
    }
}

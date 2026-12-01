package io.github.pgatzka.helios.batch.row.mapper;

import io.github.pgatzka.helios.batch.core.ExtendedRowMapper;
import io.github.pgatzka.helios.batch.row.SchemaRow;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Component;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Objects;

@Component
public class SchemaRowMapper extends ExtendedRowMapper<SchemaRow> {

    @Override
    public SchemaRow mapRow(@NonNull ResultSet rs, int rowNum) throws SQLException {
        return new SchemaRow(
                Objects.requireNonNull(getString("name", rs), "'name' must not be null")
        );
    }
}

package io.github.pgatzka.helios.batch.row.mapper;

import io.github.pgatzka.helios.batch.core.ExtendedRowMapper;
import io.github.pgatzka.helios.batch.row.ColumnRow;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Component;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Objects;

@Component
public class ColumnRowMapper extends ExtendedRowMapper<ColumnRow> {

    @Override
    public ColumnRow mapRow(@NonNull ResultSet rs, int rowNum) throws SQLException {
        return new ColumnRow(
                Objects.requireNonNull(getString("schema_name", rs), "'schema_name' must not be null"),
                Objects.requireNonNull(getString("table_name", rs), "'table_name' must not be null"),
                Objects.requireNonNull(getString("name", rs), "'name' must not be null"),
                Objects.requireNonNull(getString("type", rs), "'type' must not be null"),
                Objects.requireNonNull(getBoolean("nullable", rs), "'nullable' must not be null"),
                getInteger("precision", rs),
                getInteger("length", rs)
        );
    }

}

package io.github.pgatzka.helios.batch.row.mapper;

import io.github.pgatzka.helios.batch.core.ExtendedRowMapper;
import io.github.pgatzka.helios.batch.row.TableRow;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Component;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Objects;

@Component
public class TableRowMapper extends ExtendedRowMapper<TableRow> {

    @Override
    public TableRow mapRow(@NonNull ResultSet rs, int rowNum) throws SQLException {
        return new TableRow(
                Objects.requireNonNull(getString("schema_name", rs), "'schema_name' must not be null"),
                Objects.requireNonNull(getString("name", rs), "'name' must not be null")
        );
    }

}

package io.github.pgatzka.helios.batch.row.mapper;

import io.github.pgatzka.helios.batch.row.SchemaRow;
import java.sql.ResultSet;
import java.sql.SQLException;
import org.jspecify.annotations.NonNull;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Component;

@Component
public class SchemaRowMapper implements RowMapper<SchemaRow> {

    @Override
    public SchemaRow mapRow(@NonNull ResultSet rs, int rowNum) throws SQLException {
        return new SchemaRow(rs.getString("name"));
    }
}

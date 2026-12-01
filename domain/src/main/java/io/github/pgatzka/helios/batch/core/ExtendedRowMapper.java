package io.github.pgatzka.helios.batch.core;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.RowMapper;

import java.sql.ResultSet;
import java.sql.SQLException;

public abstract class ExtendedRowMapper<R> implements RowMapper<R> {

    protected @Nullable String getString(@NonNull String column, @NonNull ResultSet rs) throws SQLException {
        String value = rs.getString(column);
        return value != null ? value.strip() : null;
    }

    protected @Nullable Boolean getBoolean(@NonNull String column, @NonNull ResultSet rs) throws SQLException {
        return rs.getBoolean(column);
    }

    protected @Nullable Integer getInteger(@NonNull String column, @NonNull ResultSet rs) throws SQLException {
        return rs.getObject(column) == null ? null : rs.getInt(column);
    }

}

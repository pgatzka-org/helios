package io.github.pgatzka.helios.batch.row.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.mockito.Mockito.when;

import io.github.pgatzka.helios.batch.row.ColumnRow;
import java.sql.ResultSet;
import java.sql.SQLException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ColumnRowMapperTest {

    private final ColumnRowMapper mapper = new ColumnRowMapper();

    @Mock
    private ResultSet resultSet;

    /** A fully populated numeric column; individual tests override single values. */
    @BeforeEach
    void stubRow() throws SQLException {
        when(resultSet.getString("schema_name")).thenReturn("sales");
        when(resultSet.getString("table_name")).thenReturn("customer");
        when(resultSet.getString("name")).thenReturn("balance");
        when(resultSet.getString("type")).thenReturn("numeric");
        when(resultSet.getBoolean("nullable")).thenReturn(true);
        when(resultSet.wasNull()).thenReturn(false);
        when(resultSet.getObject("precision")).thenReturn(12);
        when(resultSet.getInt("precision")).thenReturn(12);
        when(resultSet.getObject("length")).thenReturn(null);
    }

    @Test
    void mapsAllColumns() throws SQLException {
        assertThat(mapper.mapRow(resultSet, 0))
                .isEqualTo(new ColumnRow("sales", "customer", "balance", "numeric", true, 12, null));
    }

    @Test
    void mapsLengthAndMissingPrecision() throws SQLException {
        when(resultSet.getString("name")).thenReturn("email");
        when(resultSet.getString("type")).thenReturn("character varying");
        when(resultSet.getBoolean("nullable")).thenReturn(false);
        when(resultSet.getObject("precision")).thenReturn(null);
        when(resultSet.getObject("length")).thenReturn(255);
        when(resultSet.getInt("length")).thenReturn(255);

        assertThat(mapper.mapRow(resultSet, 0))
                .isEqualTo(new ColumnRow("sales", "customer", "email", "character varying", false, null, 255));
    }

    @Test
    void stripsStringValues() throws SQLException {
        when(resultSet.getString("schema_name")).thenReturn(" sales ");
        when(resultSet.getString("table_name")).thenReturn(" customer ");
        when(resultSet.getString("name")).thenReturn(" balance ");
        when(resultSet.getString("type")).thenReturn(" numeric ");

        assertThat(mapper.mapRow(resultSet, 0))
                .isEqualTo(new ColumnRow("sales", "customer", "balance", "numeric", true, 12, null));
    }

    @ParameterizedTest
    @ValueSource(strings = {"schema_name", "table_name", "name", "type"})
    void rejectsMissingRequiredString(String column) throws SQLException {
        when(resultSet.getString(column)).thenReturn(null);

        assertThatNullPointerException()
                .isThrownBy(() -> mapper.mapRow(resultSet, 0))
                .withMessage("'" + column + "' must not be null");
    }

    /** {@code columns.sql} yields NULL when {@code is_nullable} is neither YES nor NO. */
    @Test
    void rejectsMissingNullable() throws SQLException {
        when(resultSet.getBoolean("nullable")).thenReturn(false);
        when(resultSet.wasNull()).thenReturn(true);

        assertThatNullPointerException()
                .isThrownBy(() -> mapper.mapRow(resultSet, 0))
                .withMessage("'nullable' must not be null");
    }
}

package io.github.pgatzka.helios.batch.row.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.mockito.Mockito.when;

import io.github.pgatzka.helios.batch.row.TableRow;
import java.sql.ResultSet;
import java.sql.SQLException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class TableRowMapperTest {

    private final TableRowMapper mapper = new TableRowMapper();

    @Mock
    private ResultSet resultSet;

    @Test
    void mapsSchemaNameAndName() throws SQLException {
        when(resultSet.getString("schema_name")).thenReturn("sales");
        when(resultSet.getString("name")).thenReturn("customer");

        assertThat(mapper.mapRow(resultSet, 0)).isEqualTo(new TableRow("sales", "customer"));
    }

    @Test
    void stripsValues() throws SQLException {
        when(resultSet.getString("schema_name")).thenReturn(" sales ");
        when(resultSet.getString("name")).thenReturn("\tcustomer ");

        assertThat(mapper.mapRow(resultSet, 0)).isEqualTo(new TableRow("sales", "customer"));
    }

    @Test
    void rejectsMissingSchemaName() throws SQLException {
        when(resultSet.getString("schema_name")).thenReturn(null);
        when(resultSet.getString("name")).thenReturn("customer");

        assertThatNullPointerException()
                .isThrownBy(() -> mapper.mapRow(resultSet, 0))
                .withMessage("'schema_name' must not be null");
    }

    @Test
    void rejectsMissingName() throws SQLException {
        when(resultSet.getString("schema_name")).thenReturn("sales");
        when(resultSet.getString("name")).thenReturn(null);

        assertThatNullPointerException()
                .isThrownBy(() -> mapper.mapRow(resultSet, 0))
                .withMessage("'name' must not be null");
    }
}

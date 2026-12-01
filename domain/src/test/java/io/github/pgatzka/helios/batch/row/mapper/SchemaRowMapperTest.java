package io.github.pgatzka.helios.batch.row.mapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.mockito.Mockito.when;

import io.github.pgatzka.helios.batch.row.SchemaRow;
import java.sql.ResultSet;
import java.sql.SQLException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class SchemaRowMapperTest {

    private final SchemaRowMapper mapper = new SchemaRowMapper();

    @Mock
    private ResultSet resultSet;

    @Test
    void mapsName() throws SQLException {
        when(resultSet.getString("name")).thenReturn("public");

        assertThat(mapper.mapRow(resultSet, 0)).isEqualTo(new SchemaRow("public"));
    }

    @Test
    void stripsName() throws SQLException {
        when(resultSet.getString("name")).thenReturn("  public ");

        assertThat(mapper.mapRow(resultSet, 0)).isEqualTo(new SchemaRow("public"));
    }

    @Test
    void rejectsMissingName() throws SQLException {
        when(resultSet.getString("name")).thenReturn(null);

        assertThatNullPointerException()
                .isThrownBy(() -> mapper.mapRow(resultSet, 0))
                .withMessage("'name' must not be null");
    }
}

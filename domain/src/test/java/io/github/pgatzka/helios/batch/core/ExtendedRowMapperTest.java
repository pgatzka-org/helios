package io.github.pgatzka.helios.batch.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.sql.ResultSet;
import java.sql.SQLException;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ExtendedRowMapperTest {

    private static final String COLUMN = "column";

    private final ExtendedRowMapper<Object> mapper = new ExtendedRowMapper<>() {
        @Override
        public Object mapRow(ResultSet rs, int rowNum) {
            throw new UnsupportedOperationException();
        }
    };

    @Mock
    private ResultSet resultSet;

    @Nested
    class GetString {

        @Test
        void returnsValueUnchangedWhenItHasNoSurroundingWhitespace() throws SQLException {
            when(resultSet.getString(COLUMN)).thenReturn("public");

            assertThat(mapper.getString(COLUMN, resultSet)).isEqualTo("public");
        }

        @ParameterizedTest
        @ValueSource(strings = {"  public", "public  ", "  public  ", "\tpublic\n", " public "})
        void stripsSurroundingWhitespace(String raw) throws SQLException {
            when(resultSet.getString(COLUMN)).thenReturn(raw);

            assertThat(mapper.getString(COLUMN, resultSet)).isEqualTo("public");
        }

        @Test
        void keepsInnerWhitespace() throws SQLException {
            when(resultSet.getString(COLUMN)).thenReturn(" character varying ");

            assertThat(mapper.getString(COLUMN, resultSet)).isEqualTo("character varying");
        }

        @Test
        void returnsEmptyStringForBlankValue() throws SQLException {
            when(resultSet.getString(COLUMN)).thenReturn("   ");

            assertThat(mapper.getString(COLUMN, resultSet)).isEmpty();
        }

        @Test
        void returnsNullForSqlNull() throws SQLException {
            when(resultSet.getString(COLUMN)).thenReturn(null);

            assertThat(mapper.getString(COLUMN, resultSet)).isNull();
        }
    }

    @Nested
    class GetBoolean {

        @ParameterizedTest
        @ValueSource(booleans = {true, false})
        void returnsValueWhenNotSqlNull(boolean value) throws SQLException {
            when(resultSet.getBoolean(COLUMN)).thenReturn(value);
            when(resultSet.wasNull()).thenReturn(false);

            assertThat(mapper.getBoolean(COLUMN, resultSet)).isEqualTo(value);
        }

        @Test
        void returnsNullInsteadOfFalseForSqlNull() throws SQLException {
            when(resultSet.getBoolean(COLUMN)).thenReturn(false);
            when(resultSet.wasNull()).thenReturn(true);

            assertThat(mapper.getBoolean(COLUMN, resultSet)).isNull();
        }
    }

    @Nested
    class GetInteger {

        @ParameterizedTest
        @ValueSource(ints = {0, 1, -1, 64, Integer.MAX_VALUE})
        void returnsValueWhenNotSqlNull(int value) throws SQLException {
            when(resultSet.getObject(COLUMN)).thenReturn(value);
            when(resultSet.getInt(COLUMN)).thenReturn(value);

            assertThat(mapper.getInteger(COLUMN, resultSet)).isEqualTo(value);
        }

        @Test
        void returnsNullInsteadOfZeroForSqlNull() throws SQLException {
            when(resultSet.getObject(COLUMN)).thenReturn(null);

            assertThat(mapper.getInteger(COLUMN, resultSet)).isNull();
            verify(resultSet, never()).getInt(COLUMN);
        }
    }
}

package io.github.pgatzka.helios.domain.dwo;

import io.github.pgatzka.helios.domain.core.DataWriteObject;
import io.github.pgatzka.helios.domain.dro.ColumnInfoDRO;
import java.time.LocalDateTime;
import java.util.UUID;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

public record ColumnInfoDWO(
        @Nullable Long id,
        @Nullable UUID key,
        @NonNull String name,
        long tableInfoId,
        @NonNull String type,
        boolean nullable,
        @Nullable Integer precision,
        @Nullable Integer length,
        @NonNull LocalDateTime timestamp)
        implements DataWriteObject {

    public static ColumnInfoDWO update(
            @NonNull ColumnInfoDRO dro,
            @NonNull String type,
            boolean nullable,
            @Nullable Integer precision,
            @Nullable Integer length,
            @NonNull LocalDateTime timestamp) {
        return new ColumnInfoDWO(
                dro.id(), dro.key(), dro.name(), dro.tableInfoId(), type, nullable, precision, length, timestamp);
    }
}

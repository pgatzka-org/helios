package io.github.pgatzka.helios.domain.dro;

import io.github.pgatzka.helios.domain.core.DataReadObject;
import java.time.LocalDateTime;
import java.util.UUID;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

public record ColumnInfoDRO(
        long id,
        @NonNull UUID key,
        @NonNull String name,
        long tableInfoId,
        @NonNull String type,
        boolean nullable,
        @Nullable Integer precision,
        @Nullable Integer length,
        @NonNull LocalDateTime timestamp)
        implements DataReadObject {}

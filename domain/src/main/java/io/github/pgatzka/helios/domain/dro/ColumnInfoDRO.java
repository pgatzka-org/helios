package io.github.pgatzka.helios.domain.dro;

import io.github.pgatzka.helios.domain.core.DataReadObject;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

public record ColumnInfoDRO(long id, @NonNull UUID key, @NonNull String name, long tableInfoId, @NonNull String type,
                            boolean nullable,
                            @Nullable Integer precision, @Nullable Integer length)
        implements DataReadObject {
}

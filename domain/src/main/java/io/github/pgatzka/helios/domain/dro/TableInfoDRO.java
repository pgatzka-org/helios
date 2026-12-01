package io.github.pgatzka.helios.domain.dro;

import io.github.pgatzka.helios.domain.core.DataReadObject;
import java.time.LocalDateTime;
import java.util.UUID;
import org.jspecify.annotations.NonNull;

public record TableInfoDRO(
        long id,
        @NonNull UUID key,
        @NonNull String name,
        long schemaInfoId,
        @NonNull LocalDateTime timestamp) implements DataReadObject {}

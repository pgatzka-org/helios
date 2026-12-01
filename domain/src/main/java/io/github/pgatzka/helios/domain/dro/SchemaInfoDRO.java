package io.github.pgatzka.helios.domain.dro;

import io.github.pgatzka.helios.domain.core.DataReadObject;
import java.time.LocalDateTime;
import java.util.UUID;
import org.jspecify.annotations.NonNull;

public record SchemaInfoDRO(
        long id,
        @NonNull UUID key,
        @NonNull String name,
        long infoSourceId,
        @NonNull LocalDateTime timestamp) implements DataReadObject {}

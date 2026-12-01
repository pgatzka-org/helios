package io.github.pgatzka.helios.domain.dwo;

import io.github.pgatzka.helios.domain.core.DataWriteObject;
import io.github.pgatzka.helios.domain.dro.SchemaInfoDRO;
import java.time.LocalDateTime;
import java.util.UUID;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

public record SchemaInfoDWO(
        @Nullable Long id,
        @Nullable UUID key,
        @NonNull String name,
        long infoSourceId,
        @NonNull LocalDateTime timestamp)
        implements DataWriteObject {

    public static SchemaInfoDWO update(SchemaInfoDRO dro, @NonNull LocalDateTime timestamp) {
        return new SchemaInfoDWO(dro.id(), dro.key(), dro.name(), dro.infoSourceId(), timestamp);
    }
}

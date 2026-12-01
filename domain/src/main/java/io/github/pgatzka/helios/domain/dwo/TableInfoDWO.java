package io.github.pgatzka.helios.domain.dwo;

import io.github.pgatzka.helios.domain.core.DataWriteObject;
import io.github.pgatzka.helios.domain.dro.TableInfoDRO;
import java.time.LocalDateTime;
import java.util.UUID;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

public record TableInfoDWO(
        @Nullable Long id,
        @Nullable UUID key,
        @NonNull String name,
        long schemaInfoId,
        @NonNull LocalDateTime timestamp)
        implements DataWriteObject {

    public static TableInfoDWO update(TableInfoDRO dro, @NonNull LocalDateTime timestamp) {
        return new TableInfoDWO(dro.id(), dro.key(), dro.name(), dro.schemaInfoId(), timestamp);
    }
}

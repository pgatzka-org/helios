package io.github.pgatzka.helios.domain.dwo;

import io.github.pgatzka.helios.domain.core.DataWriteObject;
import io.github.pgatzka.helios.domain.dro.SchemaInfoDRO;
import java.util.UUID;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

public record SchemaInfoDWO(
        @Nullable Long id, @Nullable UUID key, @NonNull String name, long infoSourceId) implements DataWriteObject {

    public static SchemaInfoDWO update(SchemaInfoDRO dro) {
        return new SchemaInfoDWO(dro.id(), dro.key(), dro.name(), dro.infoSourceId());
    }
}

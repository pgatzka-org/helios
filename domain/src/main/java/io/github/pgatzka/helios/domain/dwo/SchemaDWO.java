package io.github.pgatzka.helios.domain.dwo;

import io.github.pgatzka.helios.domain.core.DataWriteObject;
import io.github.pgatzka.helios.domain.dro.SchemaDRO;
import java.util.UUID;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

public record SchemaDWO(
        @Nullable Long id, @Nullable UUID key, @NonNull String name, long infoSourceId) implements DataWriteObject {

    public static SchemaDWO update(SchemaDRO dro) {
        return new SchemaDWO(dro.id(), dro.key(), dro.name(), dro.infoSourceId());
    }
}

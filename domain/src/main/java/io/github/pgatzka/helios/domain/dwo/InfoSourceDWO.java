package io.github.pgatzka.helios.domain.dwo;

import io.github.pgatzka.helios.domain.core.DataWriteObject;
import io.github.pgatzka.helios.domain.dro.InfoSourceDRO;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import java.util.UUID;

public record InfoSourceDWO(@Nullable Long id, @Nullable UUID key, @NonNull String name,
                            boolean active) implements DataWriteObject {

    public static InfoSourceDWO update(InfoSourceDRO dro, boolean active) {
        return new InfoSourceDWO(dro.id(), dro.key(), dro.name(), active);
    }

}

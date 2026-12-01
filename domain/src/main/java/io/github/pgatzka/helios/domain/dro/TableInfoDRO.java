package io.github.pgatzka.helios.domain.dro;

import io.github.pgatzka.helios.domain.core.DataReadObject;
import org.jspecify.annotations.NonNull;

import java.util.UUID;

public record TableInfoDRO(long id, @NonNull UUID key, @NonNull String name, long schemaInfoId)
        implements DataReadObject {}

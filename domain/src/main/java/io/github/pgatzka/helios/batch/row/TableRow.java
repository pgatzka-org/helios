package io.github.pgatzka.helios.batch.row;

import org.jspecify.annotations.NonNull;

public record TableRow(@NonNull String schemaName, @NonNull String name) {

}

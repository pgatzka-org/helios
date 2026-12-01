package io.github.pgatzka.helios.batch.row;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

public record ColumnRow(
        @NonNull String schemaName,
        @NonNull String tableName,
        @NonNull String name,
        @NonNull String type,
        boolean nullable,
        @Nullable Integer precision,
        @Nullable Integer length) {}

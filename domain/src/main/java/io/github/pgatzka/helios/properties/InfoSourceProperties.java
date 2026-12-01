package io.github.pgatzka.helios.properties;

import com.zaxxer.hikari.HikariConfig;
import org.springframework.boot.context.properties.bind.DefaultValue;

public record InfoSourceProperties(
        HikariConfig config, @DefaultValue("false") boolean active) {}

package io.github.pgatzka.helios.properties;

import com.zaxxer.hikari.HikariConfig;
import java.time.Duration;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * @param refreshInterval the pause between the end of one load of this info source and the start of the next
 */
public record InfoSourceProperties(
        HikariConfig config,
        @DefaultValue("false") boolean active,
        @DefaultValue("1h") Duration refreshInterval) {

    public InfoSourceProperties {
        if (refreshInterval == null || !refreshInterval.isPositive()) {
            throw new IllegalArgumentException("refresh-interval must be a positive duration");
        }
    }
}

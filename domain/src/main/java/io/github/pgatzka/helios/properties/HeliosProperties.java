package io.github.pgatzka.helios.properties;

import com.zaxxer.hikari.HikariConfig;
import java.util.LinkedHashMap;
import java.util.Map;
import lombok.Getter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter
@ConfigurationProperties("helios")
public class HeliosProperties {

    private final Map<String, HikariConfig> infoSources = new LinkedHashMap<>();

}

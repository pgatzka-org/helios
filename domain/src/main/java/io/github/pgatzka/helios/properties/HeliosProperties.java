package io.github.pgatzka.helios.properties;

import com.zaxxer.hikari.HikariConfig;
import lombok.Getter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.LinkedHashMap;
import java.util.Map;

@Getter
@ConfigurationProperties("helios")
public class HeliosProperties {

    private final Map<String, HikariConfig> infoSources = new LinkedHashMap<>();

}

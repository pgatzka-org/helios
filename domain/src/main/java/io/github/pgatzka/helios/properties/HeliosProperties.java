package io.github.pgatzka.helios.properties;

import java.util.LinkedHashMap;
import java.util.Map;
import lombok.Getter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter
@ConfigurationProperties("helios")
public class HeliosProperties {

    private final Map<String, InfoSourceProperties> infoSources = new LinkedHashMap<>();
}

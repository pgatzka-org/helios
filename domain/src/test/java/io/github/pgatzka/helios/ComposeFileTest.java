package io.github.pgatzka.helios;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.Yaml;

/**
 * Guards the Docker Compose file the profile {@code development} starts.
 *
 * <p>Spring Boot derives connection details from every service of that file it recognises. With a second
 * database service it finds two candidates for the database of Helios and the application does not start.
 * Every service that is only a source to read from therefore has to carry the label
 * {@code org.springframework.boot.ignore}.
 */
class ComposeFileTest {

    private static final Path COMPOSE_FILE = Path.of("..", "compose.yaml");

    private static final String CATALOG_SERVICE = "database";

    private static final String IGNORE_LABEL = "org.springframework.boot.ignore";

    @Test
    void onlyTheCatalogDatabaseProvidesConnectionDetails() throws IOException {
        List<String> providers = services().entrySet().stream()
                .filter(service -> !isIgnored(service.getValue()))
                .map(Map.Entry::getKey)
                .toList();

        assertThat(providers)
                .as("services without the label '%s'", IGNORE_LABEL)
                .containsExactly(CATALOG_SERVICE);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Map<String, Object>> services() throws IOException {
        try (InputStream compose = Files.newInputStream(COMPOSE_FILE)) {
            Map<String, Object> root = new Yaml().load(compose);
            return (Map<String, Map<String, Object>>) root.get("services");
        }
    }

    /** Compose accepts labels as a map and as a list of {@code key=value} entries. */
    private static boolean isIgnored(Map<String, Object> service) {
        Object labels = service.get("labels");
        if (labels instanceof Map<?, ?> map) {
            return "true".equalsIgnoreCase(String.valueOf(map.get(IGNORE_LABEL)));
        }
        if (labels instanceof Collection<?> list) {
            return list.stream().map(String::valueOf).anyMatch((IGNORE_LABEL + "=true")::equalsIgnoreCase);
        }
        return false;
    }
}

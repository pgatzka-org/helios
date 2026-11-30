package io.github.pgatzka.helios;

import com.zaxxer.hikari.HikariConfig;
import io.github.pgatzka.helios.domain.dro.InfoSourceDRO;
import io.github.pgatzka.helios.domain.dwo.InfoSourceDWO;
import io.github.pgatzka.helios.domain.service.InfoSourceService;
import io.github.pgatzka.helios.properties.HeliosProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Component
@RequiredArgsConstructor
public class DogFeeder {

    private final HeliosProperties properties;

    private final InfoSourceService infoSourceService;

    @EventListener(ApplicationReadyEvent.class)
    public void onApplicationReadyEvent() {
        log.info("Syncing info sources");

        Map<String, Boolean> desired = properties.getInfoSources().entrySet().stream()
                .collect(Collectors.toMap(Map.Entry::getKey, e -> isActive(e.getValue())));

        Map<String, InfoSourceDRO> existing = infoSourceService.findAll().stream()
                .collect(Collectors.toMap(InfoSourceDRO::name, Function.identity()));

        existing.forEach((name, source) -> {
            boolean active = desired.getOrDefault(name, false);
            if (source.active() == active) {
                log.info("Info source '{}' stays {}", name, label(active));
                return;
            }
            log.info("Switching info source '{}' to {}", name, label(active));
            infoSourceService.upsert(InfoSourceDWO.update(source, active));
        });

        desired.forEach((name, active) -> {
            if (existing.containsKey(name)) {
                return;
            }
            log.info("Creating info source '{}' as {}", name, label(active));
            infoSourceService.upsert(new InfoSourceDWO(null, null, name, active));
        });
    }

    private static boolean isActive(HikariConfig source) {
        return Boolean.parseBoolean(source.getDataSourceProperties().getProperty("active", "false"));
    }

    private static String label(boolean active) {
        return active ? "active" : "inactive";
    }
}

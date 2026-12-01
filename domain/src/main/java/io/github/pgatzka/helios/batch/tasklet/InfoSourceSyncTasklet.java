package io.github.pgatzka.helios.batch.tasklet;

import com.zaxxer.hikari.HikariConfig;
import io.github.pgatzka.helios.domain.dro.InfoSourceDRO;
import io.github.pgatzka.helios.domain.dwo.InfoSourceDWO;
import io.github.pgatzka.helios.domain.service.InfoSourceService;
import io.github.pgatzka.helios.properties.HeliosProperties;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.springframework.batch.core.scope.context.ChunkContext;
import org.springframework.batch.core.step.StepContribution;
import org.springframework.batch.core.step.tasklet.Tasklet;
import org.springframework.batch.infrastructure.repeat.RepeatStatus;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class InfoSourceSyncTasklet implements Tasklet {

    private final HeliosProperties properties;

    private final InfoSourceService infoSourceService;

    @Override
    public @Nullable RepeatStatus execute(@NonNull StepContribution contribution, @NonNull ChunkContext chunkContext)
            throws Exception {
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
        return RepeatStatus.FINISHED;
    }

    private static boolean isActive(HikariConfig source) {
        return Boolean.parseBoolean(source.getDataSourceProperties().getProperty("active", "false"));
    }

    private static String label(boolean active) {
        return active ? "active" : "inactive";
    }
}

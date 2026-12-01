package io.github.pgatzka.helios.batch;

import io.github.pgatzka.helios.batch.factory.JobFactory;
import io.github.pgatzka.helios.domain.dro.InfoSourceDRO;
import io.github.pgatzka.helios.domain.service.InfoSourceService;
import io.github.pgatzka.helios.properties.HeliosProperties;
import io.github.pgatzka.helios.service.InfoSourceSyncService;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Starts the load job: once for all active info sources when the application is ready, and from then on
 * periodically per info source, each with the refresh interval of its configuration.
 */
@Slf4j
@Configuration
@EnableScheduling
@RequiredArgsConstructor
public class ScheduleConfiguration {

    private final JobOperator jobOperator;

    private final JobFactory jobFactory;

    private final InfoSourceService infoSourceService;

    private final InfoSourceSyncService infoSourceSyncService;

    private final HeliosProperties properties;

    private final TaskScheduler taskScheduler;

    @EventListener(ApplicationReadyEvent.class)
    void onApplicationReadyEvent() throws Exception {
        load();
        scheduleRefreshes();
    }

    /** Loads all active info sources in one run of the load job. */
    void load() throws Exception {
        infoSourceSyncService.sync();

        List<InfoSourceDRO> activeInfoSources = infoSourceService.findAllActive();
        if (activeInfoSources.isEmpty()) {
            log.warn("No active info sources, skipping load job");
            return;
        }

        start(activeInfoSources);
    }

    /**
     * Loads a single info source again. Runs on the scheduler, so nothing may escape: a failed refresh is logged
     * and the next one is attempted as planned.
     */
    void refresh(String name) {
        try {
            infoSourceSyncService.sync();

            Optional<InfoSourceDRO> infoSource = infoSourceService.findAllActive().stream()
                    .filter(candidate -> candidate.name().equals(name))
                    .findFirst();
            if (infoSource.isEmpty()) {
                log.warn("Info source '{}' is not active, skipping refresh", name);
                return;
            }

            JobExecution execution = start(List.of(infoSource.get()));
            if (execution.getStatus() != BatchStatus.COMPLETED) {
                log.error("Refresh of info source '{}' ended with status {}", name, execution.getStatus());
            }
        } catch (Exception e) {
            log.error("Refresh of info source '{}' failed", name, e);
        }
    }

    /**
     * The delay is measured from the end of one refresh to the start of the next, so a refresh of an info source
     * never starts while the previous one is still running. The first refresh is due one interval after the load
     * on startup.
     */
    private void scheduleRefreshes() {
        properties.getInfoSources().forEach((name, infoSource) -> {
            if (!infoSource.active()) {
                return;
            }
            Duration interval = infoSource.refreshInterval();
            log.info("Refreshing info source '{}' every {}", name, interval);
            taskScheduler.scheduleWithFixedDelay(
                    () -> refresh(name), Instant.now().plus(interval), interval);
        });
    }

    private JobExecution start(List<InfoSourceDRO> infoSources) throws Exception {
        LocalDateTime timestamp = LocalDateTime.now().truncatedTo(ChronoUnit.MICROS);
        return jobOperator.start(
                jobFactory.loadJob(infoSources),
                new JobParametersBuilder()
                        .addLocalDateTime(JobFactory.TIMESTAMP_PARAMETER, timestamp)
                        .toJobParameters());
    }
}

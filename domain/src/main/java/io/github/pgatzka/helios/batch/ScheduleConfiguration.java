package io.github.pgatzka.helios.batch;

import io.github.pgatzka.helios.batch.factory.JobFactory;
import io.github.pgatzka.helios.domain.dro.InfoSourceDRO;
import io.github.pgatzka.helios.domain.service.InfoSourceService;
import io.github.pgatzka.helios.service.InfoSourceSyncService;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.event.EventListener;

@Slf4j
@Configuration
@RequiredArgsConstructor
public class ScheduleConfiguration {

    private final JobOperator jobOperator;

    private final JobFactory jobFactory;

    private final InfoSourceService infoSourceService;

    private final InfoSourceSyncService infoSourceSyncService;

    @EventListener(ApplicationReadyEvent.class)
    void onApplicationReadyEvent() throws Exception {
        infoSourceSyncService.sync();

        List<InfoSourceDRO> activeInfoSources = infoSourceService.findAllActive();
        if (activeInfoSources.isEmpty()) {
            log.warn("No active info sources, skipping load job");
            return;
        }

        LocalDateTime timestamp = LocalDateTime.now().truncatedTo(ChronoUnit.MICROS);
        jobOperator.start(
                jobFactory.loadJob(activeInfoSources),
                new JobParametersBuilder()
                        .addLocalDateTime(JobFactory.TIMESTAMP_PARAMETER, timestamp)
                        .toJobParameters());
    }
}

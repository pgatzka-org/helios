package io.github.pgatzka.helios.batch;

import io.github.pgatzka.helios.batch.factory.JobFactory;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.event.EventListener;

@Configuration
@RequiredArgsConstructor
public class ScheduleConfiguration {

    private final JobOperator jobOperator;

    private final JobFactory jobFactory;

    @EventListener(ApplicationReadyEvent.class)
    void onApplicationReadyEvent() throws Exception {
        jobOperator.start(
                jobFactory.loadJob(),
                new JobParametersBuilder()
                        .addLocalDateTime("timestamp", LocalDateTime.now())
                        .toJobParameters());
    }
}

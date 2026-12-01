package io.github.pgatzka.helios.batch.factory;

import com.zaxxer.hikari.HikariDataSource;
import io.github.pgatzka.helios.DataSourceRegistry;
import io.github.pgatzka.helios.batch.core.InfoSourceProvider;
import io.github.pgatzka.helios.domain.dro.InfoSourceDRO;
import io.github.pgatzka.helios.exception.DomainException;
import io.github.pgatzka.helios.service.CatalogCleanupService;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.job.builder.SimpleJobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.infrastructure.repeat.RepeatStatus;
import org.springframework.context.annotation.Configuration;

@Configuration
@RequiredArgsConstructor
public class JobFactory {

    public static final String TIMESTAMP_PARAMETER = "timestamp";

    private final JobRepository jobRepository;

    private final List<InfoSourceProvider> providers;

    private final DataSourceRegistry dataSourceRegistry;

    private final CatalogCleanupService catalogCleanupService;

    public Job loadJob(List<InfoSourceDRO> infoSources) {
        if (infoSources.isEmpty()) {
            throw new IllegalArgumentException("At least one info source is required to build the load job");
        }

        List<Step> steps = new ArrayList<>();
        infoSources.forEach(infoSource -> {
            steps.add(findProvider(infoSource).createStep(infoSource, jobRepository));
            steps.add(removeStaleStep(infoSource));
        });

        SimpleJobBuilder builder = new JobBuilder("loadJob", jobRepository).start(steps.getFirst());
        steps.stream().skip(1).forEach(builder::next);
        return builder.build();
    }

    private InfoSourceProvider findProvider(InfoSourceDRO infoSource) {
        HikariDataSource dataSource = dataSourceRegistry.get(infoSource.name());

        if (dataSource.getDriverClassName() == null) {
            throw new DomainException("info source '" + infoSource.name() + "' is missing driver-class-name");
        }

        return providers.stream()
                .filter(provider -> provider.getDriverClassName().equals(dataSource.getDriverClassName()))
                .reduce((_, _) -> {
                    throw new IllegalStateException("Multiple providers found for driver class name: '"
                            + dataSource.getDriverClassName() + "'");
                })
                .orElseThrow(() -> new IllegalStateException(
                        "No provider found for driver class name: '" + dataSource.getDriverClassName() + "'"));
    }

    private Step removeStaleStep(InfoSourceDRO infoSource) {
        return new StepBuilder("removeStale-" + infoSource.name(), jobRepository)
                .tasklet((contribution, _) -> {
                    LocalDateTime timestamp = Objects.requireNonNull(
                            contribution.getStepExecution().getJobParameters().getLocalDateTime(TIMESTAMP_PARAMETER),
                            "Job parameter '" + TIMESTAMP_PARAMETER + "' must not be null");
                    catalogCleanupService.removeStale(infoSource.id(), timestamp);
                    return RepeatStatus.FINISHED;
                })
                .build();
    }
}

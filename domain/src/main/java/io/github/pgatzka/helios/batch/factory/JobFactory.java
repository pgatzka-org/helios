package io.github.pgatzka.helios.batch.factory;

import com.zaxxer.hikari.HikariDataSource;
import io.github.pgatzka.helios.DataSourceRegistry;
import io.github.pgatzka.helios.batch.core.InfoSourceProvider;
import io.github.pgatzka.helios.batch.decider.ActiveInfoSourcePresentDecider;
import io.github.pgatzka.helios.domain.service.InfoSourceService;
import io.github.pgatzka.helios.exception.DomainException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.builder.FlowBuilder;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.job.flow.Flow;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.context.annotation.Configuration;

@Slf4j
@Configuration
@RequiredArgsConstructor
public class JobFactory {

    private final JobRepository jobRepository;

    private final InfoSourceService infoSourceService;

    private final List<InfoSourceProvider> providers;

    private final DataSourceRegistry dataSourceRegistry;

    private final ActiveInfoSourcePresentDecider activeInfoSourcePresentDecider;

    private final Step infoSourceSyncStep;

    public Job loadJob() {
        return new JobBuilder("loadJob", jobRepository)
                .start(infoSourceSyncStep)
                .next(activeInfoSourcePresentDecider)
                .on("CONTINUE")
                .to(loadJobFlow())
                .from(activeInfoSourcePresentDecider)
                .on("STOP")
                .end()
                .end()
                .build();
    }

    private Flow loadJobFlow() {
        FlowBuilder<Flow> builder = new FlowBuilder<>("loadJobFlow");

        infoSourceService.findAll().forEach(infoSource -> {
            if (!infoSource.active()) {
                log.info("Skipping info source '{}' because it is inactive", infoSource.name());
                return;
            }

            HikariDataSource dataSource = dataSourceRegistry.get(infoSource.name());

            if (dataSource.getDriverClassName() == null) {
                throw new DomainException("info source '" + infoSource.name() + "' is missing driver-class-name");
            }

            InfoSourceProvider infoSourceProvider = providers.stream()
                    .filter(provider -> provider.getDriverClassName().equals(dataSource.getDriverClassName()))
                    .reduce((_, _) -> {
                        throw new IllegalStateException("Multiple providers found for driver class name: '"
                                + dataSource.getDriverClassName() + "'");
                    })
                    .orElseThrow(() -> new IllegalStateException(
                            "No provider found for driver class name: '" + dataSource.getDriverClassName() + "'"));

            builder.next(infoSourceProvider.createStep(infoSource, jobRepository));
        });

        return builder.build();
    }
}

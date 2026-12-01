package io.github.pgatzka.helios.batch.core;

import io.github.pgatzka.helios.domain.dro.InfoSourceDRO;
import org.jspecify.annotations.NonNull;
import org.springframework.batch.core.job.builder.FlowBuilder;
import org.springframework.batch.core.job.flow.Flow;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.step.builder.StepBuilder;

public interface InfoSourceProvider {

    @NonNull String getDriverClassName();

    default Step createStep(InfoSourceDRO infoSource, JobRepository jobRepository) {
        return new StepBuilder("loadStep-" + infoSource.name(), jobRepository)
                .flow(createFlow(infoSource))
                .build();
    }

    default Flow createFlow(InfoSourceDRO infoSource) {
        return buildFlow(new FlowBuilder<>("loadFlow-" + infoSource.name()), infoSource);
    }

    Flow buildFlow(FlowBuilder<Flow> builder, InfoSourceDRO infoSource);
}

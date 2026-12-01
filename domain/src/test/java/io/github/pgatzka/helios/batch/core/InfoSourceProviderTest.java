package io.github.pgatzka.helios.batch.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import io.github.pgatzka.helios.domain.dro.InfoSourceDRO;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.batch.core.job.builder.FlowBuilder;
import org.springframework.batch.core.job.flow.Flow;
import org.springframework.batch.core.job.flow.FlowStep;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.Step;

class InfoSourceProviderTest {

    private static final InfoSourceDRO ALPHA = new InfoSourceDRO(1, UUID.randomUUID(), "alpha", true);

    private static final InfoSourceDRO BETA = new InfoSourceDRO(2, UUID.randomUUID(), "beta", true);

    private final RecordingProvider provider = new RecordingProvider();

    @Test
    void createFlowNamesTheFlowAfterTheInfoSource() {
        assertThat(provider.createFlow(ALPHA).getName()).isEqualTo("loadFlow-alpha");
        assertThat(provider.createFlow(BETA).getName()).isEqualTo("loadFlow-beta");
    }

    @Test
    void createFlowHandsTheInfoSourceToTheProvider() {
        provider.createFlow(ALPHA);

        assertThat(provider.infoSources).containsExactly(ALPHA);
    }

    @Test
    void createStepNamesTheStepAfterTheInfoSource() {
        JobRepository jobRepository = mock(JobRepository.class);

        assertThat(provider.createStep(ALPHA, jobRepository).getName()).isEqualTo("loadStep-alpha");
        assertThat(provider.createStep(BETA, jobRepository).getName()).isEqualTo("loadStep-beta");
    }

    @Test
    void createStepWrapsTheFlowOfTheProvider() {
        Step step = provider.createStep(ALPHA, mock(JobRepository.class));

        assertThat(step).isInstanceOf(FlowStep.class);
        assertThat(provider.infoSources).containsExactly(ALPHA);
    }

    private static final class RecordingProvider implements InfoSourceProvider {

        private final List<InfoSourceDRO> infoSources = new ArrayList<>();

        @Override
        public String getDriverClassName() {
            return "org.postgresql.Driver";
        }

        @Override
        public Flow buildFlow(FlowBuilder<Flow> builder, InfoSourceDRO infoSource) {
            infoSources.add(infoSource);
            Step step = mock(Step.class);
            when(step.getName()).thenReturn("step-" + infoSource.name());
            return builder.start(step).build();
        }
    }
}

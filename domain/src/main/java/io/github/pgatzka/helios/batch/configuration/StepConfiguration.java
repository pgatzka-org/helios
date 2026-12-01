package io.github.pgatzka.helios.batch.configuration;

import io.github.pgatzka.helios.batch.tasklet.InfoSourceSyncTasklet;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class StepConfiguration {

    @Bean
    Step infoSourceSyncStep(JobRepository jobRepository, InfoSourceSyncTasklet infoSourceSyncTasklet) {
        return new StepBuilder(jobRepository)
                .tasklet(infoSourceSyncTasklet)
                .build();
    }

}

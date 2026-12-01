package io.github.pgatzka.helios.batch.listener;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.pgatzka.helios.domain.dro.InfoSourceDRO;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.JobInstance;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.step.StepExecution;
import org.springframework.batch.infrastructure.item.ExecutionContext;

class InfoSourceContextListenerTest {

    private static final InfoSourceDRO ALPHA = new InfoSourceDRO(7, UUID.randomUUID(), "alpha", true);

    private final StepExecution stepExecution = new StepExecution(
            1L, "loadPostgresSchemas-alpha", new JobExecution(1L, new JobInstance(1L, "loadJob"), new JobParameters()));

    /** The step scoped readers and processors resolve the info source from exactly these keys. */
    @Test
    void exposesIdAndNameOfTheInfoSourceToTheStep() {
        new InfoSourceContextListener(ALPHA).beforeStep(stepExecution);

        ExecutionContext context = stepExecution.getExecutionContext();
        assertThat(context.getLong("infoSourceId")).isEqualTo(7L);
        assertThat(context.getString("infoSourceName")).isEqualTo("alpha");
    }

    @Test
    void addsNothingElseToTheStepContext() {
        new InfoSourceContextListener(ALPHA).beforeStep(stepExecution);

        assertThat(stepExecution.getExecutionContext().toMap()).containsOnlyKeys("infoSourceId", "infoSourceName");
    }

    @Test
    void overwritesValuesLeftByAnEarlierExecution() {
        stepExecution.getExecutionContext().putLong("infoSourceId", 99L);
        stepExecution.getExecutionContext().putString("infoSourceName", "stale");

        new InfoSourceContextListener(ALPHA).beforeStep(stepExecution);

        assertThat(stepExecution.getExecutionContext().getLong("infoSourceId")).isEqualTo(7L);
        assertThat(stepExecution.getExecutionContext().getString("infoSourceName"))
                .isEqualTo("alpha");
    }

    @Test
    void doesNotTouchTheJobContext() {
        new InfoSourceContextListener(ALPHA).beforeStep(stepExecution);

        assertThat(stepExecution.getJobExecution().getExecutionContext().isEmpty())
                .isTrue();
    }
}

package io.github.pgatzka.helios.batch.listener;

import io.github.pgatzka.helios.domain.dro.InfoSourceDRO;
import lombok.RequiredArgsConstructor;
import org.springframework.batch.core.listener.StepExecutionListener;
import org.springframework.batch.core.step.StepExecution;

@RequiredArgsConstructor
public class InfoSourceContextListener implements StepExecutionListener {

    private final InfoSourceDRO infoSource;

    @Override
    public void beforeStep(StepExecution stepExecution) {
        stepExecution.getExecutionContext().put("infoSourceId", infoSource.id());
        stepExecution.getExecutionContext().put("infoSourceName", infoSource.name());
    }
}

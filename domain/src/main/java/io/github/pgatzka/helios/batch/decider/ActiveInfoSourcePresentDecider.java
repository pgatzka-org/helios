package io.github.pgatzka.helios.batch.decider;

import io.github.pgatzka.helios.domain.service.InfoSourceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.flow.FlowExecutionStatus;
import org.springframework.batch.core.job.flow.JobExecutionDecider;
import org.springframework.batch.core.step.StepExecution;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class ActiveInfoSourcePresentDecider implements JobExecutionDecider {

    private final InfoSourceService infoSourceService;

    @Override
    public FlowExecutionStatus decide(JobExecution jobExecution, @Nullable StepExecution stepExecution) {
        int activeCount = infoSourceService.countByActive();
        if (activeCount <= 0) {
            log.warn("No active info sources remain, stopping job");
        }
        return new FlowExecutionStatus(activeCount > 0 ? "CONTINUE" : "STOP");
    }

}

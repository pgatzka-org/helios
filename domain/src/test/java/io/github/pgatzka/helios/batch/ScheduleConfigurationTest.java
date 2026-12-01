package io.github.pgatzka.helios.batch;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.github.pgatzka.helios.batch.factory.JobFactory;
import io.github.pgatzka.helios.domain.dro.InfoSourceDRO;
import io.github.pgatzka.helios.domain.service.InfoSourceService;
import io.github.pgatzka.helios.service.InfoSourceSyncService;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.launch.JobOperator;

@ExtendWith(MockitoExtension.class)
class ScheduleConfigurationTest {

    private static final InfoSourceDRO ALPHA = new InfoSourceDRO(1, UUID.randomUUID(), "alpha", true);

    private static final InfoSourceDRO BETA = new InfoSourceDRO(2, UUID.randomUUID(), "beta", true);

    @Mock
    private JobOperator jobOperator;

    @Mock
    private JobFactory jobFactory;

    @Mock
    private InfoSourceService infoSourceService;

    @Mock
    private InfoSourceSyncService infoSourceSyncService;

    @InjectMocks
    private ScheduleConfiguration configuration;

    @Test
    void startsLoadJobForAllActiveInfoSources() throws Exception {
        Job job = mock(Job.class);
        when(infoSourceService.findAllActive()).thenReturn(List.of(ALPHA, BETA));
        when(jobFactory.loadJob(List.of(ALPHA, BETA))).thenReturn(job);

        configuration.onApplicationReadyEvent();

        verify(jobOperator).start(eq(job), any(JobParameters.class));
    }

    /** The job must only see info sources as they are after the configuration was applied to the database. */
    @Test
    void syncsInfoSourcesBeforeReadingTheActiveOnes() throws Exception {
        when(infoSourceService.findAllActive()).thenReturn(List.of(ALPHA));
        when(jobFactory.loadJob(List.of(ALPHA))).thenReturn(mock(Job.class));

        configuration.onApplicationReadyEvent();

        InOrder order = inOrder(infoSourceSyncService, infoSourceService, jobFactory, jobOperator);
        order.verify(infoSourceSyncService).sync();
        order.verify(infoSourceService).findAllActive();
        order.verify(jobFactory).loadJob(List.of(ALPHA));
        order.verify(jobOperator).start(any(Job.class), any(JobParameters.class));
    }

    @Test
    void passesCurrentTimeAsTimestampParameter() throws Exception {
        when(infoSourceService.findAllActive()).thenReturn(List.of(ALPHA));
        when(jobFactory.loadJob(List.of(ALPHA))).thenReturn(mock(Job.class));
        LocalDateTime before = LocalDateTime.now().truncatedTo(ChronoUnit.MICROS);

        configuration.onApplicationReadyEvent();

        LocalDateTime after = LocalDateTime.now();
        LocalDateTime timestamp = startedParameters().getLocalDateTime(JobFactory.TIMESTAMP_PARAMETER);
        assertThat(timestamp).isNotNull().isBetween(before, after);
    }

    /**
     * PostgreSQL stores timestamps with microsecond precision. A more precise job timestamp would be newer than
     * the value read back from the catalog, and the cleanup would then delete rows written by the very same run.
     */
    @Test
    void truncatesTimestampParameterToMicroseconds() throws Exception {
        when(infoSourceService.findAllActive()).thenReturn(List.of(ALPHA));
        when(jobFactory.loadJob(List.of(ALPHA))).thenReturn(mock(Job.class));

        configuration.onApplicationReadyEvent();

        LocalDateTime timestamp = startedParameters().getLocalDateTime(JobFactory.TIMESTAMP_PARAMETER);
        assertThat(timestamp).isEqualTo(timestamp.truncatedTo(ChronoUnit.MICROS));
    }

    @Test
    void passesNoOtherJobParameters() throws Exception {
        when(infoSourceService.findAllActive()).thenReturn(List.of(ALPHA));
        when(jobFactory.loadJob(List.of(ALPHA))).thenReturn(mock(Job.class));

        configuration.onApplicationReadyEvent();

        assertThat(startedParameters().parameters())
                .singleElement()
                .satisfies(parameter -> assertThat(parameter.name()).isEqualTo("timestamp"));
    }

    @Test
    void skipsLoadJobWithoutActiveInfoSources() throws Exception {
        when(infoSourceService.findAllActive()).thenReturn(List.of());

        configuration.onApplicationReadyEvent();

        verify(infoSourceSyncService).sync();
        verifyNoInteractions(jobFactory, jobOperator);
    }

    @Test
    void doesNotStartLoadJobWhenSyncFails() {
        doThrow(new IllegalStateException("sync failed"))
                .when(infoSourceSyncService)
                .sync();

        assertThatThrownBy(() -> configuration.onApplicationReadyEvent())
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("sync failed");

        verifyNoInteractions(infoSourceService, jobFactory, jobOperator);
    }

    @Test
    void doesNotStartLoadJobWhenItCannotBeBuilt() {
        when(infoSourceService.findAllActive()).thenReturn(List.of(ALPHA));
        when(jobFactory.loadJob(List.of(ALPHA)))
                .thenThrow(new IllegalStateException("Missing configuration for info source 'alpha'"));

        assertThatThrownBy(() -> configuration.onApplicationReadyEvent()).isInstanceOf(IllegalStateException.class);

        verifyNoInteractions(jobOperator);
    }

    private JobParameters startedParameters() throws Exception {
        ArgumentCaptor<JobParameters> parameters = ArgumentCaptor.forClass(JobParameters.class);
        verify(jobOperator).start(any(Job.class), parameters.capture());
        return parameters.getValue();
    }
}

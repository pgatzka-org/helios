package io.github.pgatzka.helios.batch;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.github.pgatzka.helios.batch.factory.JobFactory;
import io.github.pgatzka.helios.domain.dro.InfoSourceDRO;
import io.github.pgatzka.helios.domain.service.InfoSourceService;
import io.github.pgatzka.helios.properties.HeliosProperties;
import io.github.pgatzka.helios.properties.InfoSourceProperties;
import io.github.pgatzka.helios.service.InfoSourceSyncService;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.scheduling.TaskScheduler;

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

    @Mock
    private TaskScheduler taskScheduler;

    private final HeliosProperties properties = new HeliosProperties();

    private ScheduleConfiguration configuration;

    @BeforeEach
    void createConfiguration() {
        configuration = new ScheduleConfiguration(
                jobOperator, jobFactory, infoSourceService, infoSourceSyncService, properties, taskScheduler);
    }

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

    // ---------------------------------------------------------------------------------------------------------
    // periodic refresh
    // ---------------------------------------------------------------------------------------------------------

    @Test
    void schedulesRefreshForEveryActiveInfoSourceWithItsOwnInterval() throws Exception {
        configure("alpha", true, Duration.ofMinutes(10));
        configure("beta", true, Duration.ofHours(6));
        configure("gamma", false, Duration.ofMinutes(1));
        stubLoadJobFor(ALPHA, BETA);

        configuration.onApplicationReadyEvent();

        verify(taskScheduler)
                .scheduleWithFixedDelay(any(Runnable.class), any(Instant.class), eq(Duration.ofMinutes(10)));
        verify(taskScheduler).scheduleWithFixedDelay(any(Runnable.class), any(Instant.class), eq(Duration.ofHours(6)));
        verify(taskScheduler, times(2))
                .scheduleWithFixedDelay(any(Runnable.class), any(Instant.class), any(Duration.class));
    }

    /** The load on startup already covers the first run, so the first refresh is due one interval later. */
    @Test
    void firstRefreshIsDueOneIntervalAfterTheLoadOnStartup() throws Exception {
        configure("alpha", true, Duration.ofMinutes(10));
        stubLoadJobFor(ALPHA);
        Instant before = Instant.now();

        configuration.onApplicationReadyEvent();

        ArgumentCaptor<Instant> startTime = ArgumentCaptor.forClass(Instant.class);
        verify(taskScheduler).scheduleWithFixedDelay(any(Runnable.class), startTime.capture(), any(Duration.class));
        assertThat(startTime.getValue())
                .isBetween(before.plus(Duration.ofMinutes(10)), Instant.now().plus(Duration.ofMinutes(10)));
    }

    @Test
    void schedulesRefreshOnlyAfterTheLoadOnStartup() throws Exception {
        configure("alpha", true, Duration.ofMinutes(10));
        stubLoadJobFor(ALPHA);

        configuration.onApplicationReadyEvent();

        InOrder order = inOrder(jobOperator, taskScheduler);
        order.verify(jobOperator).start(any(Job.class), any(JobParameters.class));
        order.verify(taskScheduler)
                .scheduleWithFixedDelay(any(Runnable.class), any(Instant.class), any(Duration.class));
    }

    @Test
    void scheduledTaskStartsTheLoadJobForItsInfoSourceOnly() throws Exception {
        configure("alpha", true, Duration.ofMinutes(10));
        stubLoadJobFor(ALPHA, BETA);
        configuration.onApplicationReadyEvent();
        Job refreshJob = mock(Job.class);
        JobExecution completed = execution(BatchStatus.COMPLETED);
        when(jobFactory.loadJob(List.of(ALPHA))).thenReturn(refreshJob);
        when(jobOperator.start(eq(refreshJob), any(JobParameters.class))).thenReturn(completed);

        scheduledTask().run();

        verify(jobOperator).start(eq(refreshJob), any(JobParameters.class));
        verify(infoSourceSyncService, times(2)).sync();
    }

    @Test
    void everyRefreshGetsATimestampOfItsOwn() throws Exception {
        Job job = mock(Job.class);
        JobExecution completed = execution(BatchStatus.COMPLETED);
        when(infoSourceService.findAllActive()).thenReturn(List.of(ALPHA));
        when(jobFactory.loadJob(List.of(ALPHA))).thenReturn(job);
        when(jobOperator.start(eq(job), any(JobParameters.class))).thenReturn(completed);

        configuration.refresh("alpha");
        Thread.sleep(1);
        configuration.refresh("alpha");

        ArgumentCaptor<JobParameters> parameters = ArgumentCaptor.forClass(JobParameters.class);
        verify(jobOperator, times(2)).start(any(Job.class), parameters.capture());
        assertThat(parameters.getAllValues())
                .extracting(p -> p.getLocalDateTime(JobFactory.TIMESTAMP_PARAMETER))
                .doesNotContainNull()
                .doesNotHaveDuplicates();
    }

    @Test
    void refreshSkipsInfoSourceThatIsNotActive() {
        when(infoSourceService.findAllActive()).thenReturn(List.of(BETA));

        configuration.refresh("alpha");

        verifyNoInteractions(jobFactory, jobOperator);
    }

    /** An exception that escaped would be the last thing the scheduler does for this info source. */
    @Test
    void failedRefreshDoesNotStopTheFollowingOnes() throws Exception {
        Job job = mock(Job.class);
        JobExecution failed = execution(BatchStatus.FAILED);
        JobExecution completed = execution(BatchStatus.COMPLETED);
        when(infoSourceService.findAllActive()).thenReturn(List.of(ALPHA));
        when(jobFactory.loadJob(List.of(ALPHA))).thenReturn(job);
        when(jobOperator.start(eq(job), any(JobParameters.class)))
                .thenThrow(new IllegalStateException("source unreachable"))
                .thenReturn(failed)
                .thenReturn(completed);

        configuration.refresh("alpha");
        configuration.refresh("alpha");
        configuration.refresh("alpha");

        verify(jobOperator, times(3)).start(eq(job), any(JobParameters.class));
    }

    @Test
    void refreshSurvivesFailingSync() throws Exception {
        doThrow(new IllegalStateException("sync failed"))
                .when(infoSourceSyncService)
                .sync();

        configuration.refresh("alpha");

        verify(jobOperator, never()).start(any(Job.class), any(JobParameters.class));
    }

    private void configure(String name, boolean active, Duration refreshInterval) {
        properties.getInfoSources().put(name, new InfoSourceProperties(null, active, refreshInterval));
    }

    private void stubLoadJobFor(InfoSourceDRO... infoSources) {
        Job job = mock(Job.class);
        when(infoSourceService.findAllActive()).thenReturn(List.of(infoSources));
        when(jobFactory.loadJob(List.of(infoSources))).thenReturn(job);
    }

    private static JobExecution execution(BatchStatus status) {
        JobExecution execution = mock(JobExecution.class);
        when(execution.getStatus()).thenReturn(status);
        return execution;
    }

    private Runnable scheduledTask() {
        ArgumentCaptor<Runnable> task = ArgumentCaptor.forClass(Runnable.class);
        verify(taskScheduler).scheduleWithFixedDelay(task.capture(), any(Instant.class), any(Duration.class));
        return task.getValue();
    }

    private JobParameters startedParameters() throws Exception {
        ArgumentCaptor<JobParameters> parameters = ArgumentCaptor.forClass(JobParameters.class);
        verify(jobOperator).start(any(Job.class), parameters.capture());
        return parameters.getValue();
    }
}

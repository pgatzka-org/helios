package io.github.pgatzka.helios.batch.factory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.zaxxer.hikari.HikariDataSource;
import io.github.pgatzka.helios.DataSourceRegistry;
import io.github.pgatzka.helios.batch.core.InfoSourceProvider;
import io.github.pgatzka.helios.domain.dro.InfoSourceDRO;
import io.github.pgatzka.helios.exception.DomainException;
import io.github.pgatzka.helios.service.CatalogCleanupService;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.JobInstance;
import org.springframework.batch.core.job.SimpleJob;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.step.StepContribution;
import org.springframework.batch.core.step.StepExecution;
import org.springframework.batch.core.step.tasklet.TaskletStep;
import org.springframework.batch.infrastructure.repeat.RepeatStatus;

@ExtendWith(MockitoExtension.class)
class JobFactoryTest {

    private static final String POSTGRES_DRIVER = "org.postgresql.Driver";

    private static final String ORACLE_DRIVER = "oracle.jdbc.OracleDriver";

    private static final InfoSourceDRO ALPHA = new InfoSourceDRO(1, UUID.randomUUID(), "alpha", true);

    private static final InfoSourceDRO BETA = new InfoSourceDRO(2, UUID.randomUUID(), "beta", true);

    @Mock
    private JobRepository jobRepository;

    @Mock
    private DataSourceRegistry dataSourceRegistry;

    @Mock
    private CatalogCleanupService catalogCleanupService;

    @Test
    void rejectsEmptyInfoSourceList() {
        InfoSourceProvider provider = mock(InfoSourceProvider.class);
        JobFactory factory = factory(provider);

        assertThatIllegalArgumentException()
                .isThrownBy(() -> factory.loadJob(List.of()))
                .withMessage("At least one info source is required to build the load job");

        verifyNoInteractions(provider, dataSourceRegistry);
    }

    @Test
    void buildsLoadStepFollowedByCleanupStepForSingleInfoSource() {
        InfoSourceProvider provider = provider(POSTGRES_DRIVER);
        register(ALPHA, POSTGRES_DRIVER);
        Step loadAlpha = step("loadStep-alpha");
        when(provider.createStep(ALPHA, jobRepository)).thenReturn(loadAlpha);

        Job job = factory(provider).loadJob(List.of(ALPHA));

        assertThat(job.getName()).isEqualTo("loadJob");
        assertThat(stepNames(job)).containsExactly("loadStep-alpha", "removeStale-alpha");
        assertThat(((SimpleJob) job).getStep("loadStep-alpha")).isSameAs(loadAlpha);
    }

    /** The cleanup of a source must directly follow its own load, never run ahead of a later source's load. */
    @Test
    void interleavesLoadAndCleanupStepsInInfoSourceOrder() {
        InfoSourceProvider provider = provider(POSTGRES_DRIVER);
        register(ALPHA, POSTGRES_DRIVER);
        register(BETA, POSTGRES_DRIVER);
        stubLoadStep(provider, ALPHA, "loadStep-alpha");
        stubLoadStep(provider, BETA, "loadStep-beta");

        Job job = factory(provider).loadJob(List.of(BETA, ALPHA));

        assertThat(stepNames(job))
                .containsExactly("loadStep-beta", "removeStale-beta", "loadStep-alpha", "removeStale-alpha");
    }

    @Test
    void picksTheProviderMatchingTheDriverOfEachInfoSource() {
        InfoSourceProvider postgres = provider(POSTGRES_DRIVER);
        InfoSourceProvider oracle = provider(ORACLE_DRIVER);
        register(ALPHA, POSTGRES_DRIVER);
        register(BETA, ORACLE_DRIVER);
        stubLoadStep(postgres, ALPHA, "loadStep-alpha");
        stubLoadStep(oracle, BETA, "loadStep-beta");

        factory(postgres, oracle).loadJob(List.of(ALPHA, BETA));

        verify(postgres).createStep(ALPHA, jobRepository);
        verify(postgres, never()).createStep(BETA, jobRepository);
        verify(oracle).createStep(BETA, jobRepository);
        verify(oracle, never()).createStep(ALPHA, jobRepository);
    }

    @Test
    void failsWhenInfoSourceHasNoDriverClassName() {
        InfoSourceProvider provider = mock(InfoSourceProvider.class);
        register(ALPHA, null);

        assertThatThrownBy(() -> factory(provider).loadJob(List.of(ALPHA)))
                .isInstanceOf(DomainException.class)
                .hasMessage("info source 'alpha' is missing driver-class-name");

        verifyNoInteractions(provider);
    }

    @Test
    void failsWhenNoProviderSupportsTheDriver() {
        InfoSourceProvider provider = provider(POSTGRES_DRIVER);
        register(ALPHA, ORACLE_DRIVER);

        assertThatIllegalStateException()
                .isThrownBy(() -> factory(provider).loadJob(List.of(ALPHA)))
                .withMessage("No provider found for driver class name: 'oracle.jdbc.OracleDriver'");

        verify(provider, never()).createStep(any(), any());
    }

    @Test
    void failsWithoutAnyProvider() {
        register(ALPHA, POSTGRES_DRIVER);

        assertThatIllegalStateException()
                .isThrownBy(() -> factory().loadJob(List.of(ALPHA)))
                .withMessage("No provider found for driver class name: 'org.postgresql.Driver'");
    }

    @Test
    void failsWhenSeveralProvidersSupportTheDriver() {
        InfoSourceProvider first = provider(POSTGRES_DRIVER);
        InfoSourceProvider second = provider(POSTGRES_DRIVER);
        register(ALPHA, POSTGRES_DRIVER);

        assertThatIllegalStateException()
                .isThrownBy(() -> factory(first, second).loadJob(List.of(ALPHA)))
                .withMessage("Multiple providers found for driver class name: 'org.postgresql.Driver'");

        verify(first, never()).createStep(any(), any());
        verify(second, never()).createStep(any(), any());
    }

    /** An info source that is active in the database but absent from (or inactive in) the configuration. */
    @Test
    void failsWhenInfoSourceHasNoRegisteredDataSource() {
        InfoSourceProvider provider = mock(InfoSourceProvider.class);
        when(dataSourceRegistry.get("alpha"))
                .thenThrow(new IllegalStateException("Missing configuration for info source 'alpha'"));

        assertThatIllegalStateException()
                .isThrownBy(() -> factory(provider).loadJob(List.of(ALPHA)))
                .withMessage("Missing configuration for info source 'alpha'");
    }

    @Test
    void cleanupStepRemovesEverythingOlderThanTheJobTimestamp() throws Exception {
        LocalDateTime timestamp = LocalDateTime.of(2026, 1, 1, 12, 0, 0, 123_456_000);
        TaskletStep cleanup = cleanupStep(ALPHA);
        JobParameters parameters = new JobParametersBuilder()
                .addLocalDateTime(JobFactory.TIMESTAMP_PARAMETER, timestamp)
                .toJobParameters();

        RepeatStatus status = cleanup.getTasklet().execute(contribution(cleanup, parameters), null);

        assertThat(status).isEqualTo(RepeatStatus.FINISHED);
        verify(catalogCleanupService).removeStale(ALPHA.id(), timestamp);
    }

    @Test
    void cleanupStepTargetsItsOwnInfoSource() throws Exception {
        LocalDateTime timestamp = LocalDateTime.of(2026, 1, 1, 12, 0);
        InfoSourceProvider provider = provider(POSTGRES_DRIVER);
        register(ALPHA, POSTGRES_DRIVER);
        register(BETA, POSTGRES_DRIVER);
        stubLoadStep(provider, ALPHA, "loadStep-alpha");
        stubLoadStep(provider, BETA, "loadStep-beta");
        SimpleJob job = (SimpleJob) factory(provider).loadJob(List.of(ALPHA, BETA));
        TaskletStep cleanupBeta = (TaskletStep) job.getStep("removeStale-beta");
        JobParameters parameters = new JobParametersBuilder()
                .addLocalDateTime(JobFactory.TIMESTAMP_PARAMETER, timestamp)
                .toJobParameters();

        cleanupBeta.getTasklet().execute(contribution(cleanupBeta, parameters), null);

        verify(catalogCleanupService).removeStale(BETA.id(), timestamp);
        verify(catalogCleanupService, never()).removeStale(ALPHA.id(), timestamp);
    }

    /** Without a timestamp every catalog entry would count as stale, so the cleanup has to refuse to run. */
    @Test
    void cleanupStepRefusesToRunWithoutTimestampParameter() {
        TaskletStep cleanup = cleanupStep(ALPHA);

        assertThatNullPointerException()
                .isThrownBy(() -> cleanup.getTasklet().execute(contribution(cleanup, new JobParameters()), null))
                .withMessage("Job parameter 'timestamp' must not be null");

        verifyNoInteractions(catalogCleanupService);
    }

    private TaskletStep cleanupStep(InfoSourceDRO infoSource) {
        InfoSourceProvider provider = provider(POSTGRES_DRIVER);
        register(infoSource, POSTGRES_DRIVER);
        stubLoadStep(provider, infoSource, "loadStep-" + infoSource.name());
        SimpleJob job = (SimpleJob) factory(provider).loadJob(List.of(infoSource));
        return (TaskletStep) job.getStep("removeStale-" + infoSource.name());
    }

    private static StepContribution contribution(Step step, JobParameters parameters) {
        JobExecution jobExecution = new JobExecution(1L, new JobInstance(1L, "loadJob"), parameters);
        return new StepExecution(1L, step.getName(), jobExecution).createStepContribution();
    }

    private JobFactory factory(InfoSourceProvider... providers) {
        return new JobFactory(jobRepository, List.of(providers), dataSourceRegistry, catalogCleanupService);
    }

    private void register(InfoSourceDRO infoSource, String driverClassName) {
        HikariDataSource dataSource = mock(HikariDataSource.class);
        when(dataSource.getDriverClassName()).thenReturn(driverClassName);
        when(dataSourceRegistry.get(infoSource.name())).thenReturn(dataSource);
    }

    private static InfoSourceProvider provider(String driverClassName) {
        InfoSourceProvider provider = mock(InfoSourceProvider.class);
        when(provider.getDriverClassName()).thenReturn(driverClassName);
        return provider;
    }

    private void stubLoadStep(InfoSourceProvider provider, InfoSourceDRO infoSource, String name) {
        Step step = step(name);
        when(provider.createStep(infoSource, jobRepository)).thenReturn(step);
    }

    private static Step step(String name) {
        Step step = mock(Step.class);
        lenient().when(step.getName()).thenReturn(name);
        return step;
    }

    private static List<String> stepNames(Job job) {
        return List.copyOf(((SimpleJob) job).getStepNames());
    }
}

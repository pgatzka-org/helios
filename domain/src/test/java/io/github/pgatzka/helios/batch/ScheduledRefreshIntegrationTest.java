package io.github.pgatzka.helios.batch;

import static io.github.pgatzka.helios.jooq.Tables.INFO_SOURCE;
import static io.github.pgatzka.helios.jooq.Tables.SCHEMA_INFO;
import static io.github.pgatzka.helios.test.configuration.InfoSourcesTestConfiguration.ALPHA;
import static io.github.pgatzka.helios.test.configuration.InfoSourcesTestConfiguration.BETA;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import io.github.pgatzka.helios.DataSourceRegistry;
import io.github.pgatzka.helios.domain.dro.SchemaInfoDRO;
import io.github.pgatzka.helios.domain.service.InfoSourceService;
import io.github.pgatzka.helios.domain.service.SchemaInfoService;
import io.github.pgatzka.helios.test.configuration.InfoSourcesTestConfiguration;
import io.github.pgatzka.helios.test.configuration.TestcontainersConfiguration;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;

/**
 * Proves that the schedule starts the load job again without anyone triggering it: the source {@code alpha} is
 * refreshed every few hundred milliseconds, while {@code beta} keeps the default interval and is therefore only
 * loaded on startup. The tests never start a run themselves.
 */
@SpringBootTest(properties = "helios.info-sources.alpha.refresh-interval=250ms")
@Import({TestcontainersConfiguration.class, InfoSourcesTestConfiguration.class})
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class ScheduledRefreshIntegrationTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(30);

    @Autowired
    private DataSourceRegistry dataSourceRegistry;

    @Autowired
    private JdbcTemplate catalog;

    @Autowired
    private InfoSourceService infoSourceService;

    @Autowired
    private SchemaInfoService schemaInfoService;

    @Test
    void scheduleStartsTheLoadJobAgainAndAgain() {
        long executionsSoFar = jobExecutions();

        await().atMost(TIMEOUT)
                .untilAsserted(() -> assertThat(jobExecutions()).isGreaterThanOrEqualTo(executionsSoFar + 2));
    }

    @Test
    void scheduledRunPicksUpChangesOfTheSource() {
        JdbcTemplate alpha = new JdbcTemplate(dataSourceRegistry.get(ALPHA));
        alpha.execute("CREATE SCHEMA refreshed");

        await().atMost(TIMEOUT)
                .untilAsserted(() -> assertThat(schemaNames(ALPHA)).contains("refreshed"));

        alpha.execute("DROP SCHEMA refreshed");

        await().atMost(TIMEOUT)
                .untilAsserted(() -> assertThat(schemaNames(ALPHA)).doesNotContain("refreshed"));
    }

    /** Every info source follows its own interval: the short one of alpha must not speed up beta. */
    @Test
    void scheduledRunLoadsOnlyItsOwnInfoSource() {
        long startupExecution =
                catalog.queryForObject("SELECT min(job_execution_id) FROM batch_job_execution", Long.class);

        await().atMost(TIMEOUT).untilAsserted(() -> assertThat(jobExecutions()).isGreaterThanOrEqualTo(3));

        assertThat(stepNames("job_execution_id = ?", startupExecution))
                .contains("removeStale-" + ALPHA, "removeStale-" + BETA);
        assertThat(stepNames("job_execution_id > ?", startupExecution))
                .contains("removeStale-" + ALPHA)
                .noneMatch(name -> name.endsWith("-" + BETA));
    }

    private long jobExecutions() {
        return catalog.queryForObject("SELECT count(*) FROM batch_job_execution", Long.class);
    }

    private List<String> stepNames(String condition, long jobExecutionId) {
        return catalog.queryForList(
                "SELECT step_name FROM batch_step_execution WHERE " + condition, String.class, jobExecutionId);
    }

    private List<String> schemaNames(String infoSourceName) {
        long infoSourceId = infoSourceService
                .find(INFO_SOURCE.NAME.eq(infoSourceName))
                .orElseThrow()
                .id();
        return schemaInfoService.findAll(SCHEMA_INFO.INFO_SOURCE_ID.eq(infoSourceId)).stream()
                .map(SchemaInfoDRO::name)
                .toList();
    }
}

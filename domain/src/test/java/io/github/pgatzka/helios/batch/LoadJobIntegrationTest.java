package io.github.pgatzka.helios.batch;

import static io.github.pgatzka.helios.jooq.Tables.COLUMN_INFO;
import static io.github.pgatzka.helios.jooq.Tables.INFO_SOURCE;
import static io.github.pgatzka.helios.jooq.Tables.SCHEMA_INFO;
import static io.github.pgatzka.helios.jooq.Tables.TABLE_INFO;
import static io.github.pgatzka.helios.test.configuration.InfoSourcesTestConfiguration.ALPHA;
import static io.github.pgatzka.helios.test.configuration.InfoSourcesTestConfiguration.BETA;
import static io.github.pgatzka.helios.test.configuration.InfoSourcesTestConfiguration.GAMMA;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.assertj.core.groups.Tuple.tuple;

import io.github.pgatzka.helios.DataSourceRegistry;
import io.github.pgatzka.helios.domain.dro.ColumnInfoDRO;
import io.github.pgatzka.helios.domain.dro.InfoSourceDRO;
import io.github.pgatzka.helios.domain.dro.SchemaInfoDRO;
import io.github.pgatzka.helios.domain.dro.TableInfoDRO;
import io.github.pgatzka.helios.domain.dwo.InfoSourceDWO;
import io.github.pgatzka.helios.domain.dwo.SchemaInfoDWO;
import io.github.pgatzka.helios.domain.service.ColumnInfoService;
import io.github.pgatzka.helios.domain.service.InfoSourceService;
import io.github.pgatzka.helios.domain.service.SchemaInfoService;
import io.github.pgatzka.helios.domain.service.TableInfoService;
import io.github.pgatzka.helios.test.configuration.InfoSourcesTestConfiguration;
import io.github.pgatzka.helios.test.configuration.TestcontainersConfiguration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;

/**
 * Runs the load job end to end: the configured info sources are real PostgreSQL databases whose structure the
 * tests change between runs, and the assertions read the resulting catalog.
 *
 * <p>A run is triggered the same way the application triggers it on startup, through
 * {@link ScheduleConfiguration#onApplicationReadyEvent()}.
 */
@SpringBootTest
@Import({TestcontainersConfiguration.class, InfoSourcesTestConfiguration.class})
class LoadJobIntegrationTest {

    /** Schemas the tests create in the source databases; they are dropped again before every test. */
    private static final List<String> TEST_SCHEMAS = List.of("sales", "staging", "archive");

    @Autowired
    private ScheduleConfiguration scheduleConfiguration;

    @Autowired
    private DataSourceRegistry dataSourceRegistry;

    @Autowired
    private JdbcTemplate catalog;

    @Autowired
    private InfoSourceService infoSourceService;

    @Autowired
    private SchemaInfoService schemaInfoService;

    @Autowired
    private TableInfoService tableInfoService;

    @Autowired
    private ColumnInfoService columnInfoService;

    private JdbcTemplate alpha;

    private JdbcTemplate beta;

    @BeforeEach
    void resetSourcesAndCatalog() {
        alpha = new JdbcTemplate(dataSourceRegistry.get(ALPHA));
        beta = new JdbcTemplate(dataSourceRegistry.get(BETA));
        for (JdbcTemplate source : List.of(alpha, beta)) {
            TEST_SCHEMAS.forEach(schema -> source.execute("DROP SCHEMA IF EXISTS " + schema + " CASCADE"));
        }
        catalog.update("DELETE FROM column_info");
        catalog.update("DELETE FROM table_info");
        catalog.update("DELETE FROM schema_info");
        catalog.update("DELETE FROM info_source WHERE name NOT IN (?, ?, ?)", ALPHA, BETA, GAMMA);
    }

    // ---------------------------------------------------------------------------------------------------------
    // info sources
    // ---------------------------------------------------------------------------------------------------------

    @Test
    void registersConfiguredInfoSourcesOnStartup() {
        assertThat(infoSourceService.findAll())
                .extracting(InfoSourceDRO::name, InfoSourceDRO::active)
                .containsExactlyInAnyOrder(tuple(ALPHA, true), tuple(BETA, true), tuple(GAMMA, false));
    }

    @Test
    void runsLoadJobOnStartup() {
        Map<String, Object> first = catalog.queryForMap(
                "SELECT status, exit_code FROM batch_job_execution ORDER BY job_execution_id LIMIT 1");

        assertThat(first).containsEntry("status", "COMPLETED").containsEntry("exit_code", "COMPLETED");
    }

    @Test
    void opensNoConnectionPoolForInactiveInfoSource() {
        assertThatIllegalStateException().isThrownBy(() -> dataSourceRegistry.get(GAMMA));
    }

    @Test
    void doesNotLoadInactiveInfoSource() throws Exception {
        runLoadJob();

        assertThat(schemaInfoService.count(
                        SCHEMA_INFO.INFO_SOURCE_ID.eq(infoSource(GAMMA).id())))
                .isZero();
        assertThat(lastStepExecutions()).extracting(StepResult::name).noneMatch(name -> name.endsWith("-" + GAMMA));
    }

    @Test
    void reactivatesInfoSourceThatWasSwitchedOffInTheDatabase() throws Exception {
        alpha.execute("CREATE SCHEMA sales");
        infoSourceService.upsert(InfoSourceDWO.update(infoSource(ALPHA), false));

        runLoadJob();

        assertThat(infoSource(ALPHA).active()).isTrue();
        assertThat(schemaNames(ALPHA)).contains("sales");
    }

    /** A source that was removed from the configuration must not break the job for the remaining sources. */
    @Test
    void deactivatesAndSkipsInfoSourceThatIsNotConfigured() throws Exception {
        InfoSourceDRO legacy = infoSourceService.upsert(new InfoSourceDWO(null, null, "legacy", true));
        LocalDateTime longAgo = LocalDateTime.of(2020, 1, 1, 0, 0);
        schemaInfoService.upsert(new SchemaInfoDWO(null, null, "sales", legacy.id(), longAgo));
        alpha.execute("CREATE SCHEMA sales");

        runLoadJob();

        assertThat(lastJobStatus()).isEqualTo("COMPLETED");
        assertThat(infoSource("legacy").active()).isFalse();
        assertThat(lastStepExecutions()).extracting(StepResult::name).noneMatch(name -> name.endsWith("-legacy"));
        assertThat(schemaInfoService.findAll(SCHEMA_INFO.INFO_SOURCE_ID.eq(legacy.id())))
                .extracting(SchemaInfoDRO::name, SchemaInfoDRO::timestamp)
                .containsExactly(tuple("sales", longAgo));
        assertThat(schemaNames(ALPHA)).contains("sales");
    }

    // ---------------------------------------------------------------------------------------------------------
    // loading
    // ---------------------------------------------------------------------------------------------------------

    @Test
    void loadsSchemas() throws Exception {
        alpha.execute("CREATE SCHEMA sales");
        alpha.execute("CREATE SCHEMA staging");

        runLoadJob();

        assertThat(schemaNames(ALPHA)).contains("sales", "staging", "public", "information_schema", "pg_catalog");
        assertThat(schemaNames(ALPHA)).doesNotHaveDuplicates().doesNotContain("archive");
    }

    @Test
    void loadsSchemaWithoutTables() throws Exception {
        alpha.execute("CREATE SCHEMA staging");

        runLoadJob();

        assertThat(tableNames(ALPHA, "staging")).isEmpty();
    }

    @Test
    void loadsTablesIntoTheirSchemas() throws Exception {
        alpha.execute("CREATE SCHEMA sales");
        alpha.execute("CREATE SCHEMA archive");
        alpha.execute("CREATE TABLE sales.customer (id bigint)");
        alpha.execute("CREATE TABLE sales.invoice (id bigint)");
        alpha.execute("CREATE TABLE archive.customer (id bigint)");

        runLoadJob();

        assertThat(tableNames(ALPHA, "sales")).containsExactlyInAnyOrder("customer", "invoice");
        assertThat(tableNames(ALPHA, "archive")).containsExactly("customer");
        assertThat(table(ALPHA, "sales", "customer").id())
                .isNotEqualTo(table(ALPHA, "archive", "customer").id());
    }

    /** The source queries only consider base tables; views would otherwise show up as tables with columns. */
    @Test
    void ignoresViews() throws Exception {
        alpha.execute("CREATE SCHEMA sales");
        alpha.execute("CREATE TABLE sales.customer (id bigint, name text)");
        alpha.execute("CREATE VIEW sales.customer_names AS SELECT name FROM sales.customer");

        runLoadJob();

        assertThat(tableNames(ALPHA, "sales")).containsExactly("customer");
        assertThat(columnInfoService.count(COLUMN_INFO.TABLE_INFO_ID.notIn(tableInfoService.findAll().stream()
                        .map(TableInfoDRO::id)
                        .toList())))
                .isZero();
    }

    @Test
    void loadsTableWithoutColumns() throws Exception {
        alpha.execute("CREATE SCHEMA sales");
        alpha.execute("CREATE TABLE sales.marker ()");

        runLoadJob();

        assertThat(columns(ALPHA, "sales", "marker")).isEmpty();
    }

    @Test
    void loadsColumnsWithTypeNullabilityPrecisionAndLength() throws Exception {
        alpha.execute("CREATE SCHEMA sales");
        alpha.execute("""
                CREATE TABLE sales.customer (
                    id         bigint       NOT NULL,
                    rank       integer,
                    name       varchar(120) NOT NULL,
                    country    char(2),
                    note       text,
                    balance    numeric(12, 2),
                    active     boolean      NOT NULL,
                    created_at timestamp    NOT NULL
                )
                """);

        runLoadJob();

        assertThat(columns(ALPHA, "sales", "customer").values())
                .extracting(
                        ColumnInfoDRO::name,
                        ColumnInfoDRO::type,
                        ColumnInfoDRO::nullable,
                        ColumnInfoDRO::precision,
                        ColumnInfoDRO::length)
                .containsExactlyInAnyOrder(
                        tuple("id", "bigint", false, 64, null),
                        tuple("rank", "integer", true, 32, null),
                        tuple("name", "character varying", false, null, 120),
                        tuple("country", "character", true, null, 2),
                        tuple("note", "text", true, null, null),
                        tuple("balance", "numeric", true, 12, null),
                        tuple("active", "boolean", false, null, null),
                        tuple("created_at", "timestamp without time zone", false, null, null));
    }

    @Test
    void keepsColumnsOfEquallyNamedTablesApart() throws Exception {
        alpha.execute("CREATE SCHEMA sales");
        alpha.execute("CREATE SCHEMA archive");
        alpha.execute("CREATE TABLE sales.customer (id bigint, name text)");
        alpha.execute("CREATE TABLE archive.customer (id integer)");

        runLoadJob();

        assertThat(columns(ALPHA, "sales", "customer")).containsOnlyKeys("id", "name");
        assertThat(columns(ALPHA, "archive", "customer")).containsOnlyKeys("id");
        assertThat(columns(ALPHA, "sales", "customer").get("id").type()).isEqualTo("bigint");
        assertThat(columns(ALPHA, "archive", "customer").get("id").type()).isEqualTo("integer");
    }

    @Test
    void preservesCaseAndSpecialCharactersOfIdentifiers() throws Exception {
        alpha.execute("CREATE SCHEMA sales");
        alpha.execute("CREATE TABLE sales.\"Order Items\" (\"Unit Price\" numeric(8, 2), \"größe\" integer)");

        runLoadJob();

        assertThat(tableNames(ALPHA, "sales")).containsExactly("Order Items");
        assertThat(columns(ALPHA, "sales", "Order Items")).containsOnlyKeys("Unit Price", "größe");
    }

    @Test
    void loadsSystemCatalogOfTheSource() throws Exception {
        runLoadJob();

        assertThat(tableNames(ALPHA, "pg_catalog")).contains("pg_class", "pg_attribute", "pg_namespace");
        assertThat(columns(ALPHA, "pg_catalog", "pg_namespace")).containsKeys("oid", "nspname");
    }

    // ---------------------------------------------------------------------------------------------------------
    // several sources
    // ---------------------------------------------------------------------------------------------------------

    @Test
    void keepsCatalogsOfDifferentInfoSourcesApart() throws Exception {
        alpha.execute("CREATE SCHEMA sales");
        alpha.execute("CREATE TABLE sales.customer (id bigint, name text)");
        beta.execute("CREATE SCHEMA sales");
        beta.execute("CREATE TABLE sales.customer (id integer)");
        beta.execute("CREATE TABLE sales.supplier (id integer)");
        beta.execute("CREATE SCHEMA archive");

        runLoadJob();

        assertThat(schema(ALPHA, "sales").id())
                .isNotEqualTo(schema(BETA, "sales").id());
        assertThat(schemaNames(ALPHA)).doesNotContain("archive");
        assertThat(schemaNames(BETA)).contains("archive");
        assertThat(tableNames(ALPHA, "sales")).containsExactly("customer");
        assertThat(tableNames(BETA, "sales")).containsExactlyInAnyOrder("customer", "supplier");
        assertThat(columns(ALPHA, "sales", "customer")).containsOnlyKeys("id", "name");
        assertThat(columns(BETA, "sales", "customer")).containsOnlyKeys("id");
        assertThat(columns(BETA, "sales", "customer").get("id").type()).isEqualTo("integer");
    }

    @Test
    void changeInOneSourceDoesNotAffectTheCatalogOfTheOther() throws Exception {
        alpha.execute("CREATE SCHEMA sales");
        alpha.execute("CREATE TABLE sales.customer (id bigint)");
        beta.execute("CREATE SCHEMA sales");
        beta.execute("CREATE TABLE sales.customer (id bigint)");
        runLoadJob();
        TableInfoDRO betaCustomer = table(BETA, "sales", "customer");

        alpha.execute("DROP SCHEMA sales CASCADE");
        runLoadJob();

        assertThat(schemaNames(ALPHA)).doesNotContain("sales");
        assertThat(table(BETA, "sales", "customer").id()).isEqualTo(betaCustomer.id());
        assertThat(columns(BETA, "sales", "customer")).containsOnlyKeys("id");
    }

    // ---------------------------------------------------------------------------------------------------------
    // job execution
    // ---------------------------------------------------------------------------------------------------------

    @Test
    void completesWithLoadAndCleanupStepsForEveryActiveInfoSource() throws Exception {
        runLoadJob();

        assertThat(lastJobStatus()).isEqualTo("COMPLETED");
        assertThat(lastStepExecutions())
                .extracting(StepResult::name, StepResult::status)
                .containsExactlyInAnyOrder(
                        tuple("loadStep-alpha", "COMPLETED"),
                        tuple("loadPostgresSchemas-alpha", "COMPLETED"),
                        tuple("loadPostgresTables-alpha", "COMPLETED"),
                        tuple("loadPostgresColumns-alpha", "COMPLETED"),
                        tuple("removeStale-alpha", "COMPLETED"),
                        tuple("loadStep-beta", "COMPLETED"),
                        tuple("loadPostgresSchemas-beta", "COMPLETED"),
                        tuple("loadPostgresTables-beta", "COMPLETED"),
                        tuple("loadPostgresColumns-beta", "COMPLETED"),
                        tuple("removeStale-beta", "COMPLETED"));
    }

    @Test
    void writesEverythingItReads() throws Exception {
        alpha.execute("CREATE SCHEMA sales");
        alpha.execute("CREATE TABLE sales.customer (id bigint, name text)");

        runLoadJob();

        long alphaId = infoSource(ALPHA).id();
        Map<String, StepResult> steps =
                lastStepExecutions().stream().collect(Collectors.toMap(StepResult::name, Function.identity()));
        StepResult schemas = steps.get("loadPostgresSchemas-alpha");
        StepResult tables = steps.get("loadPostgresTables-alpha");
        StepResult columns = steps.get("loadPostgresColumns-alpha");
        assertThat(schemas.writeCount())
                .isEqualTo(schemas.readCount())
                .isEqualTo(schemaNames(ALPHA).size());
        assertThat(tables.writeCount())
                .isEqualTo(tables.readCount())
                .isEqualTo(catalog.queryForObject("""
                        SELECT count(*) FROM table_info t JOIN schema_info s ON s.id = t.schema_info_id
                        WHERE s.info_source_id = ?
                        """, Long.class, alphaId));
        assertThat(columns.writeCount())
                .isEqualTo(columns.readCount())
                .isEqualTo(catalog.queryForObject("""
                        SELECT count(*) FROM column_info c
                        JOIN table_info t ON t.id = c.table_info_id
                        JOIN schema_info s ON s.id = t.schema_info_id
                        WHERE s.info_source_id = ?
                        """, Long.class, alphaId));
    }

    /** One timestamp per run, shared by all sources and levels, is what the cleanup relies on. */
    @Test
    void stampsEveryRowOfARunWithTheJobTimestamp() throws Exception {
        alpha.execute("CREATE SCHEMA sales");
        alpha.execute("CREATE TABLE sales.customer (id bigint)");

        runLoadJob();

        Set<LocalDateTime> timestamps = catalogTimestamps();
        assertThat(timestamps).hasSize(1);
        assertThat(timestamps.iterator().next()).isEqualTo(lastJobTimestamp());
    }

    // ---------------------------------------------------------------------------------------------------------
    // repeated runs
    // ---------------------------------------------------------------------------------------------------------

    @Test
    void repeatedRunKeepsIdsAndKeysAndCreatesNoDuplicates() throws Exception {
        alpha.execute("CREATE SCHEMA sales");
        alpha.execute("CREATE TABLE sales.customer (id bigint NOT NULL, name varchar(120))");
        runLoadJob();
        List<SchemaInfoDRO> schemas = schemaInfoService.findAll();
        List<TableInfoDRO> tables = tableInfoService.findAll();
        List<ColumnInfoDRO> columns = columnInfoService.findAll();

        runLoadJob();

        assertThat(schemaInfoService.findAll())
                .extracting(SchemaInfoDRO::id, SchemaInfoDRO::key, SchemaInfoDRO::name, SchemaInfoDRO::infoSourceId)
                .containsExactlyInAnyOrderElementsOf(schemas.stream()
                        .map(s -> tuple(s.id(), s.key(), s.name(), s.infoSourceId()))
                        .toList());
        assertThat(tableInfoService.findAll())
                .extracting(TableInfoDRO::id, TableInfoDRO::key, TableInfoDRO::name, TableInfoDRO::schemaInfoId)
                .containsExactlyInAnyOrderElementsOf(tables.stream()
                        .map(t -> tuple(t.id(), t.key(), t.name(), t.schemaInfoId()))
                        .toList());
        assertThat(columnInfoService.findAll())
                .usingRecursiveFieldByFieldElementComparatorIgnoringFields("timestamp")
                .containsExactlyInAnyOrderElementsOf(columns);
    }

    @Test
    void repeatedRunAdvancesTheTimestampOfEveryRow() throws Exception {
        alpha.execute("CREATE SCHEMA sales");
        alpha.execute("CREATE TABLE sales.customer (id bigint)");
        runLoadJob();
        LocalDateTime firstRun = lastJobTimestamp();

        runLoadJob();

        LocalDateTime secondRun = lastJobTimestamp();
        assertThat(secondRun).isAfter(firstRun);
        assertThat(catalogTimestamps()).containsExactly(secondRun);
    }

    @Test
    void picksUpNewSchemasTablesAndColumns() throws Exception {
        alpha.execute("CREATE SCHEMA sales");
        alpha.execute("CREATE TABLE sales.customer (id bigint)");
        runLoadJob();
        TableInfoDRO customer = table(ALPHA, "sales", "customer");
        ColumnInfoDRO id = columns(ALPHA, "sales", "customer").get("id");

        alpha.execute("ALTER TABLE sales.customer ADD COLUMN email varchar(255)");
        alpha.execute("CREATE TABLE sales.invoice (id bigint, total numeric(10, 2))");
        alpha.execute("CREATE SCHEMA archive");
        alpha.execute("CREATE TABLE archive.customer (id bigint)");
        runLoadJob();

        assertThat(table(ALPHA, "sales", "customer").id()).isEqualTo(customer.id());
        assertThat(columns(ALPHA, "sales", "customer")).containsOnlyKeys("id", "email");
        assertThat(columns(ALPHA, "sales", "customer").get("id").id()).isEqualTo(id.id());
        assertThat(columns(ALPHA, "sales", "customer").get("email").length()).isEqualTo(255);
        assertThat(columns(ALPHA, "sales", "invoice")).containsOnlyKeys("id", "total");
        assertThat(tableNames(ALPHA, "archive")).containsExactly("customer");
    }

    @Test
    void removesDroppedColumn() throws Exception {
        alpha.execute("CREATE SCHEMA sales");
        alpha.execute("CREATE TABLE sales.customer (id bigint, name text, legacy_code text)");
        runLoadJob();
        ColumnInfoDRO id = columns(ALPHA, "sales", "customer").get("id");

        alpha.execute("ALTER TABLE sales.customer DROP COLUMN legacy_code");
        runLoadJob();

        assertThat(columns(ALPHA, "sales", "customer")).containsOnlyKeys("id", "name");
        assertThat(columns(ALPHA, "sales", "customer").get("id").id()).isEqualTo(id.id());
    }

    @Test
    void removesDroppedTableWithItsColumns() throws Exception {
        alpha.execute("CREATE SCHEMA sales");
        alpha.execute("CREATE TABLE sales.customer (id bigint)");
        alpha.execute("CREATE TABLE sales.invoice (id bigint, total numeric(10, 2))");
        runLoadJob();
        TableInfoDRO invoice = table(ALPHA, "sales", "invoice");

        alpha.execute("DROP TABLE sales.invoice");
        runLoadJob();

        assertThat(tableNames(ALPHA, "sales")).containsExactly("customer");
        assertThat(columnInfoService.count(COLUMN_INFO.TABLE_INFO_ID.eq(invoice.id())))
                .isZero();
        assertThat(columns(ALPHA, "sales", "customer")).containsOnlyKeys("id");
    }

    @Test
    void removesDroppedSchemaWithItsTablesAndColumns() throws Exception {
        alpha.execute("CREATE SCHEMA sales");
        alpha.execute("CREATE TABLE sales.customer (id bigint)");
        alpha.execute("CREATE SCHEMA staging");
        alpha.execute("CREATE TABLE staging.import (payload text)");
        runLoadJob();
        SchemaInfoDRO staging = schema(ALPHA, "staging");
        TableInfoDRO stagingImport = table(ALPHA, "staging", "import");

        alpha.execute("DROP SCHEMA staging CASCADE");
        runLoadJob();

        assertThat(schemaNames(ALPHA)).contains("sales").doesNotContain("staging");
        assertThat(tableInfoService.count(TABLE_INFO.SCHEMA_INFO_ID.eq(staging.id())))
                .isZero();
        assertThat(columnInfoService.count(COLUMN_INFO.TABLE_INFO_ID.eq(stagingImport.id())))
                .isZero();
        assertThat(tableNames(ALPHA, "sales")).containsExactly("customer");
    }

    @Test
    void updatesChangedColumnInPlace() throws Exception {
        alpha.execute("CREATE SCHEMA sales");
        alpha.execute("CREATE TABLE sales.customer (code integer NOT NULL, name varchar(120) NOT NULL)");
        runLoadJob();
        ColumnInfoDRO code = columns(ALPHA, "sales", "customer").get("code");
        ColumnInfoDRO name = columns(ALPHA, "sales", "customer").get("name");

        alpha.execute("ALTER TABLE sales.customer ALTER COLUMN code TYPE varchar(10)");
        alpha.execute("ALTER TABLE sales.customer ALTER COLUMN code DROP NOT NULL");
        alpha.execute("ALTER TABLE sales.customer ALTER COLUMN name TYPE varchar(200)");
        runLoadJob();

        Map<String, ColumnInfoDRO> columns = columns(ALPHA, "sales", "customer");
        assertThat(columns.get("code"))
                .usingRecursiveComparison()
                .ignoringFields("timestamp")
                .isEqualTo(new ColumnInfoDRO(
                        code.id(), code.key(), "code", code.tableInfoId(), "character varying", true, null, 10, null));
        assertThat(columns.get("name"))
                .usingRecursiveComparison()
                .ignoringFields("timestamp")
                .isEqualTo(new ColumnInfoDRO(
                        name.id(),
                        name.key(),
                        "name",
                        name.tableInfoId(),
                        "character varying",
                        false,
                        null,
                        200,
                        null));
    }

    /** The catalog identifies entries by name, so a recreated table is the same entry with fresh columns. */
    @Test
    void treatsRecreatedTableAsTheSameCatalogEntry() throws Exception {
        alpha.execute("CREATE SCHEMA sales");
        alpha.execute("CREATE TABLE sales.customer (id bigint, old_name text)");
        runLoadJob();
        TableInfoDRO customer = table(ALPHA, "sales", "customer");

        alpha.execute("DROP TABLE sales.customer");
        alpha.execute("CREATE TABLE sales.customer (id bigint, new_name text)");
        runLoadJob();

        assertThat(table(ALPHA, "sales", "customer").id()).isEqualTo(customer.id());
        assertThat(table(ALPHA, "sales", "customer").key()).isEqualTo(customer.key());
        assertThat(columns(ALPHA, "sales", "customer")).containsOnlyKeys("id", "new_name");
    }

    @Test
    void renamedTableReplacesTheOldCatalogEntry() throws Exception {
        alpha.execute("CREATE SCHEMA sales");
        alpha.execute("CREATE TABLE sales.customer (id bigint)");
        runLoadJob();
        TableInfoDRO customer = table(ALPHA, "sales", "customer");

        alpha.execute("ALTER TABLE sales.customer RENAME TO client");
        runLoadJob();

        assertThat(tableNames(ALPHA, "sales")).containsExactly("client");
        assertThat(table(ALPHA, "sales", "client").id()).isNotEqualTo(customer.id());
        assertThat(columns(ALPHA, "sales", "client")).containsOnlyKeys("id");
    }

    // ---------------------------------------------------------------------------------------------------------
    // failure
    // ---------------------------------------------------------------------------------------------------------

    /**
     * A source that cannot be read must fail the job instead of looking like an empty source: its cleanup step
     * must not run, otherwise the whole catalog of that source would be deleted.
     */
    @Test
    @DirtiesContext(methodMode = DirtiesContext.MethodMode.AFTER_METHOD)
    void failingSourceFailsTheJobAndKeepsItsCatalog() throws Exception {
        beta.execute("CREATE SCHEMA sales");
        beta.execute("CREATE TABLE sales.customer (id bigint)");
        runLoadJob();
        SchemaInfoDRO sales = schema(BETA, "sales");
        TableInfoDRO customer = table(BETA, "sales", "customer");
        int betaSchemas = schemaNames(BETA).size();

        dataSourceRegistry.get(BETA).close();
        runLoadJob();

        assertThat(lastJobStatus()).isEqualTo("FAILED");
        assertThat(lastStepExecutions())
                .extracting(StepResult::name, StepResult::status)
                .contains(tuple("loadPostgresSchemas-beta", "FAILED"), tuple("loadStep-beta", "FAILED"))
                .doesNotContain(tuple("removeStale-beta", "COMPLETED"));
        assertThat(lastStepExecutions())
                .extracting(StepResult::name)
                .doesNotContain("loadPostgresTables-beta", "loadPostgresColumns-beta", "removeStale-beta");
        assertThat(schemaNames(BETA)).hasSize(betaSchemas);
        assertThat(schema(BETA, "sales")).isEqualTo(sales);
        assertThat(table(BETA, "sales", "customer")).isEqualTo(customer);
        assertThat(columns(BETA, "sales", "customer")).containsOnlyKeys("id");
    }

    // ---------------------------------------------------------------------------------------------------------
    // helpers
    // ---------------------------------------------------------------------------------------------------------

    private void runLoadJob() throws Exception {
        scheduleConfiguration.onApplicationReadyEvent();
    }

    private InfoSourceDRO infoSource(String name) {
        return infoSourceService.find(INFO_SOURCE.NAME.eq(name)).orElseThrow();
    }

    private List<String> schemaNames(String infoSourceName) {
        return schemaInfoService
                .findAll(
                        SCHEMA_INFO.INFO_SOURCE_ID.eq(infoSource(infoSourceName).id()))
                .stream()
                .map(SchemaInfoDRO::name)
                .toList();
    }

    private SchemaInfoDRO schema(String infoSourceName, String schemaName) {
        return schemaInfoService
                .findByInfoSourceIdAndName(infoSource(infoSourceName).id(), schemaName)
                .orElseThrow(() -> new AssertionError("No schema '" + schemaName + "' in " + infoSourceName));
    }

    private List<String> tableNames(String infoSourceName, String schemaName) {
        return tableInfoService
                .findAll(TABLE_INFO.SCHEMA_INFO_ID.eq(
                        schema(infoSourceName, schemaName).id()))
                .stream()
                .map(TableInfoDRO::name)
                .toList();
    }

    private TableInfoDRO table(String infoSourceName, String schemaName, String tableName) {
        return tableInfoService
                .findBySchemaInfoIdAndName(schema(infoSourceName, schemaName).id(), tableName)
                .orElseThrow(() -> new AssertionError("No table '" + schemaName + "." + tableName + "'"));
    }

    private Map<String, ColumnInfoDRO> columns(String infoSourceName, String schemaName, String tableName) {
        long tableId = table(infoSourceName, schemaName, tableName).id();
        return columnInfoService.findAll(COLUMN_INFO.TABLE_INFO_ID.eq(tableId)).stream()
                .collect(Collectors.toMap(ColumnInfoDRO::name, Function.identity()));
    }

    private Set<LocalDateTime> catalogTimestamps() {
        return Stream.of(
                        schemaInfoService.findAll().stream().map(SchemaInfoDRO::timestamp),
                        tableInfoService.findAll().stream().map(TableInfoDRO::timestamp),
                        columnInfoService.findAll().stream().map(ColumnInfoDRO::timestamp))
                .flatMap(Function.identity())
                .collect(Collectors.toSet());
    }

    private long lastJobExecutionId() {
        return catalog.queryForObject("SELECT max(job_execution_id) FROM batch_job_execution", Long.class);
    }

    private String lastJobStatus() {
        return catalog.queryForObject(
                "SELECT status FROM batch_job_execution WHERE job_execution_id = ?",
                String.class,
                lastJobExecutionId());
    }

    private LocalDateTime lastJobTimestamp() {
        return catalog.queryForObject("""
                SELECT parameter_value FROM batch_job_execution_params
                WHERE job_execution_id = ? AND parameter_name = 'timestamp'
                """, (rs, _) -> LocalDateTime.parse(rs.getString(1)), lastJobExecutionId());
    }

    private List<StepResult> lastStepExecutions() {
        return catalog.query(
                """
                SELECT step_name, status, read_count, write_count FROM batch_step_execution
                WHERE job_execution_id = ? ORDER BY step_execution_id
                """,
                (rs, _) -> new StepResult(rs.getString(1), rs.getString(2), rs.getLong(3), rs.getLong(4)),
                lastJobExecutionId());
    }

    private record StepResult(String name, String status, long readCount, long writeCount) {}
}

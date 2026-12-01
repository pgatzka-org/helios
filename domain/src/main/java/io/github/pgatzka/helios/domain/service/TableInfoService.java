package io.github.pgatzka.helios.domain.service;

import static io.github.pgatzka.helios.jooq.Tables.SCHEMA_INFO;
import static io.github.pgatzka.helios.jooq.Tables.TABLE_INFO;

import io.github.pgatzka.helios.domain.core.DataWriteService;
import io.github.pgatzka.helios.domain.dro.TableInfoDRO;
import io.github.pgatzka.helios.domain.dwo.TableInfoDWO;
import io.github.pgatzka.helios.jooq.tables.records.TableInfoRecord;
import java.time.LocalDateTime;
import java.util.Optional;
import org.jooq.DSLContext;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Service;

@Service
public class TableInfoService extends DataWriteService<TableInfoRecord, TableInfoDRO, TableInfoDWO> {

    protected TableInfoService(DSLContext dsl) {
        super(dsl, TABLE_INFO);
    }

    @Override
    protected void create(TableInfoDWO object, TableInfoRecord record) {
        record.setName(object.name());
        record.setSchemaInfoId(object.schemaInfoId());
        record.setTimestamp(object.timestamp());
    }

    @Override
    protected void update(TableInfoDWO object, TableInfoRecord record) {
        record.setTimestamp(object.timestamp());
    }

    @Override
    protected TableInfoDRO toDRO(TableInfoRecord record) {
        return new TableInfoDRO(
                record.getId(), record.getKey(), record.getName(), record.getSchemaInfoId(), record.getTimestamp());
    }

    public Optional<TableInfoDRO> findBySchemaInfoIdAndName(long schemaInfoId, @NonNull String name) {
        return find(TABLE_INFO.SCHEMA_INFO_ID.eq(schemaInfoId), TABLE_INFO.NAME.eq(name));
    }

    public int deleteStale(long infoSourceId, @NonNull LocalDateTime timestamp) {
        return dsl.deleteFrom(TABLE_INFO)
                .where(TABLE_INFO.TIMESTAMP.lt(timestamp))
                .and(TABLE_INFO.SCHEMA_INFO_ID.in(dsl.select(SCHEMA_INFO.ID)
                        .from(SCHEMA_INFO)
                        .where(SCHEMA_INFO.INFO_SOURCE_ID.eq(infoSourceId))))
                .execute();
    }
}

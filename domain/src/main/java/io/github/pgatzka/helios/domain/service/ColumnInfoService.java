package io.github.pgatzka.helios.domain.service;

import static io.github.pgatzka.helios.jooq.Tables.COLUMN_INFO;
import static io.github.pgatzka.helios.jooq.Tables.SCHEMA_INFO;
import static io.github.pgatzka.helios.jooq.Tables.TABLE_INFO;

import io.github.pgatzka.helios.domain.core.DataWriteService;
import io.github.pgatzka.helios.domain.dro.ColumnInfoDRO;
import io.github.pgatzka.helios.domain.dwo.ColumnInfoDWO;
import io.github.pgatzka.helios.jooq.tables.records.ColumnInfoRecord;
import java.time.LocalDateTime;
import java.util.Optional;
import org.jooq.DSLContext;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Service;

@Service
public class ColumnInfoService extends DataWriteService<ColumnInfoRecord, ColumnInfoDRO, ColumnInfoDWO> {

    ColumnInfoService(DSLContext dsl) {
        super(dsl, COLUMN_INFO);
    }

    @Override
    protected void create(ColumnInfoDWO object, ColumnInfoRecord record) {
        record.setName(object.name());
        record.setTableInfoId(object.tableInfoId());
        record.setType(object.type());
        record.setNullable(object.nullable());
        record.setPrecision(object.precision());
        record.setLength(object.length());
        record.setTimestamp(object.timestamp());
    }

    @Override
    protected void update(ColumnInfoDWO object, ColumnInfoRecord record) {
        record.setType(object.type());
        record.setNullable(object.nullable());
        record.setPrecision(object.precision());
        record.setLength(object.length());
        record.setTimestamp(object.timestamp());
    }

    @Override
    protected ColumnInfoDRO toDRO(ColumnInfoRecord record) {
        return new ColumnInfoDRO(
                record.getId(),
                record.getKey(),
                record.getName(),
                record.getTableInfoId(),
                record.getType(),
                record.getNullable(),
                record.getPrecision(),
                record.getLength(),
                record.getTimestamp());
    }

    public Optional<ColumnInfoDRO> findByTableInfoIdAndName(long tableInfoId, @NonNull String name) {
        return find(COLUMN_INFO.TABLE_INFO_ID.eq(tableInfoId), COLUMN_INFO.NAME.eq(name));
    }

    public int deleteStale(long infoSourceId, @NonNull LocalDateTime timestamp) {
        return dsl.deleteFrom(COLUMN_INFO)
                .where(COLUMN_INFO.TIMESTAMP.lt(timestamp))
                .and(COLUMN_INFO.TABLE_INFO_ID.in(dsl.select(TABLE_INFO.ID)
                        .from(TABLE_INFO)
                        .join(SCHEMA_INFO)
                        .on(SCHEMA_INFO.ID.eq(TABLE_INFO.SCHEMA_INFO_ID))
                        .where(SCHEMA_INFO.INFO_SOURCE_ID.eq(infoSourceId))))
                .execute();
    }
}

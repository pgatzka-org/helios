package io.github.pgatzka.helios.domain.service;

import static io.github.pgatzka.helios.jooq.Tables.SCHEMA_INFO;

import io.github.pgatzka.helios.domain.core.DataWriteService;
import io.github.pgatzka.helios.domain.dro.SchemaInfoDRO;
import io.github.pgatzka.helios.domain.dwo.SchemaInfoDWO;
import io.github.pgatzka.helios.jooq.tables.records.SchemaInfoRecord;
import java.time.LocalDateTime;
import java.util.Optional;
import org.jooq.DSLContext;
import org.springframework.stereotype.Service;

@Service
public class SchemaInfoService extends DataWriteService<SchemaInfoRecord, SchemaInfoDRO, SchemaInfoDWO> {

    protected SchemaInfoService(DSLContext dsl) {
        super(dsl, SCHEMA_INFO);
    }

    @Override
    protected void create(SchemaInfoDWO object, SchemaInfoRecord record) {
        record.setName(object.name());
        record.setInfoSourceId(object.infoSourceId());
        record.setTimestamp(object.timestamp());
    }

    @Override
    protected void update(SchemaInfoDWO object, SchemaInfoRecord record) {
        record.setTimestamp(object.timestamp());
    }

    @Override
    protected SchemaInfoDRO toDRO(SchemaInfoRecord record) {
        return new SchemaInfoDRO(
                record.getId(), record.getKey(), record.getName(), record.getInfoSourceId(), record.getTimestamp());
    }

    public Optional<SchemaInfoDRO> findByInfoSourceIdAndName(long infoSourceId, String name) {
        return find(SCHEMA_INFO.INFO_SOURCE_ID.eq(infoSourceId), SCHEMA_INFO.NAME.eq(name));
    }

    public int deleteStale(long infoSourceId, LocalDateTime timestamp) {
        return dsl.deleteFrom(SCHEMA_INFO)
                .where(SCHEMA_INFO.INFO_SOURCE_ID.eq(infoSourceId))
                .and(SCHEMA_INFO.TIMESTAMP.lt(timestamp))
                .execute();
    }
}

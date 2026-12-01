package io.github.pgatzka.helios.domain.service;

import io.github.pgatzka.helios.domain.core.DataWriteService;
import io.github.pgatzka.helios.domain.dro.TableInfoDRO;
import io.github.pgatzka.helios.domain.dwo.TableInfoDWO;
import io.github.pgatzka.helios.jooq.tables.records.TableInfoRecord;
import org.jooq.DSLContext;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Service;

import java.util.Optional;

import static io.github.pgatzka.helios.jooq.Tables.TABLE_INFO;

@Service
public class TableInfoService extends DataWriteService<TableInfoRecord, TableInfoDRO, TableInfoDWO> {

    protected TableInfoService(DSLContext dsl) {
        super(dsl, TABLE_INFO);
    }

    @Override
    protected void create(TableInfoDWO object, TableInfoRecord record) {
        record.setName(object.name());
        record.setSchemaInfoId(object.schemaInfoId());
    }

    @Override
    protected void update(TableInfoDWO object, TableInfoRecord record) {

    }

    @Override
    protected TableInfoDRO toDRO(TableInfoRecord record) {
        return new TableInfoDRO(
                record.getId(),
                record.getKey(),
                record.getName(),
                record.getSchemaInfoId()
        );
    }

    public Optional<TableInfoDRO> findBySchemaInfoIdAndName(long schemaInfoId, @NonNull String name) {
        return find(TABLE_INFO.SCHEMA_INFO_ID.eq(schemaInfoId), TABLE_INFO.NAME.eq(name));
    }
}

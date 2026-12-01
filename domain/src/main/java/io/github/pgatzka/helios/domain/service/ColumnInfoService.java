package io.github.pgatzka.helios.domain.service;

import io.github.pgatzka.helios.domain.core.DataWriteService;
import io.github.pgatzka.helios.domain.dro.ColumnInfoDRO;
import io.github.pgatzka.helios.domain.dwo.ColumnInfoDWO;
import io.github.pgatzka.helios.jooq.tables.records.ColumnInfoRecord;
import org.apache.logging.log4j.util.Lazy;
import org.jooq.DSLContext;
import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Service;

import java.util.Optional;

import static io.github.pgatzka.helios.jooq.Tables.COLUMN_INFO;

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
    }

    @Override
    protected void update(ColumnInfoDWO object, ColumnInfoRecord record) {
        record.setType(object.type());
        record.setNullable(object.nullable());
        record.setPrecision(object.precision());
        record.setLength(object.length());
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
                record.getLength()
        );
    }

    public Optional<ColumnInfoDRO> findByTableInfoIdAndName(long tableInfoId, @NonNull String name) {
        return find(COLUMN_INFO.TABLE_INFO_ID.eq(tableInfoId), COLUMN_INFO.NAME.eq(name));
    }
}


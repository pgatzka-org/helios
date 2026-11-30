package io.github.pgatzka.helios.domain.core;

import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.Table;
import org.jooq.UpdatableRecord;

public abstract class DataWriteService<R extends UpdatableRecord<R>, DRO extends DataReadObject, DWO extends DataWriteObject> extends DataReadService<R, DRO> {

    protected DataWriteService(DSLContext dsl, Table<R> table) {
        super(dsl, table);
    }

    public DRO upsert(DWO object) {
        Long id = object.id();
        R record = id == null ? dsl.newRecord(table) : getRecordById(id);
        if (id == null) {
            create(object, record);
        } else {
            update(object, record);
        }
        record.store();
        return toDRO(record);
    }

    protected abstract void create(DWO object, R record);

    protected abstract void update(DWO object, R record);

}

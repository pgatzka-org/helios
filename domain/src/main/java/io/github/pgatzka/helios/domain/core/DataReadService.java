package io.github.pgatzka.helios.domain.core;

import io.github.pgatzka.helios.exception.DomainException;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.jooq.*;
import org.jooq.impl.DSL;

@RequiredArgsConstructor(access = AccessLevel.PROTECTED)
public abstract class DataReadService<R extends TableRecord<R>, DRO extends DataReadObject>
        implements RecordMapper<R, DRO> {

    protected final DSLContext dsl;

    protected final Table<R> table;

    protected final Field<Long> idField;

    public DataReadService(DSLContext dsl, Table<R> table) {
        this.dsl = dsl;
        this.table = table;
        this.idField = Objects.requireNonNull(table.field("id", Long.class), "Could not find the default id field");
    }

    public int count(Condition... conditions) {
        return dsl.fetchCount(table, conditions);
    }

    public List<DRO> findAll(Condition... conditions) {
        return toDROs(findAllRecords(conditions));
    }

    protected List<R> findAllRecords(Condition... conditions) {
        return dsl.fetch(table, conditions);
    }

    public List<DRO> findAll() {
        return findAll(DSL.trueCondition());
    }

    public Optional<DRO> find(Condition... conditions) {
        return findRecord(conditions).map(this);
    }

    protected Optional<R> findRecord(Condition... conditions) {
        return dsl.fetchOptional(table, conditions);
    }

    protected Optional<R> findRecordById(long id) {
        return findRecord(idField.eq(id));
    }

    protected R getRecordById(long id) {
        return findRecordById(id)
                .orElseThrow(() ->
                        new DomainException("Could not find record with id " + id + " on table " + table.getName()));
    }

    protected abstract DRO toDRO(R record);

    protected List<DRO> toDROs(Collection<R> record) {
        return record.stream().map(this::toDRO).toList();
    }

    @Override
    public final DRO map(R record) {
        return toDRO(record);
    }

    @Override
    public final DRO apply(R record) {
        return RecordMapper.super.apply(record);
    }
}

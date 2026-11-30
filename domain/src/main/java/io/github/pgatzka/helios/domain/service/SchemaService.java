package io.github.pgatzka.helios.domain.service;

import static io.github.pgatzka.helios.jooq.Tables.SCHEMA;

import io.github.pgatzka.helios.domain.core.DataWriteService;
import io.github.pgatzka.helios.domain.dro.SchemaDRO;
import io.github.pgatzka.helios.domain.dwo.SchemaDWO;
import io.github.pgatzka.helios.jooq.tables.records.SchemaRecord;
import java.util.Optional;
import org.jooq.DSLContext;
import org.springframework.stereotype.Service;

@Service
public class SchemaService extends DataWriteService<SchemaRecord, SchemaDRO, SchemaDWO> {

    protected SchemaService(DSLContext dsl) {
        super(dsl, SCHEMA);
    }

    @Override
    protected void create(SchemaDWO object, SchemaRecord record) {
        record.setName(object.name());
        record.setInfoSourceId(object.infoSourceId());
    }

    @Override
    protected void update(SchemaDWO object, SchemaRecord record) {}

    @Override
    protected SchemaDRO toDRO(SchemaRecord record) {
        return new SchemaDRO(record.getId(), record.getKey(), record.getName(), record.getInfoSourceId());
    }

    public Optional<SchemaDRO> findByNameAndInfoSourceId(String name, long infoSourceId) {
        return find(SCHEMA.NAME.eq(name), SCHEMA.INFO_SOURCE_ID.eq(infoSourceId));
    }
}

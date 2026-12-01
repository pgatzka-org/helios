package io.github.pgatzka.helios.domain.service;

import static io.github.pgatzka.helios.jooq.Tables.INFO_SOURCE;

import io.github.pgatzka.helios.domain.core.DataWriteService;
import io.github.pgatzka.helios.domain.dro.InfoSourceDRO;
import io.github.pgatzka.helios.domain.dwo.InfoSourceDWO;
import io.github.pgatzka.helios.jooq.tables.records.InfoSourceRecord;
import java.util.Optional;

import org.jooq.Condition;
import org.jooq.DSLContext;
import org.springframework.stereotype.Service;

@Service
public class InfoSourceService extends DataWriteService<InfoSourceRecord, InfoSourceDRO, InfoSourceDWO> {

    protected InfoSourceService(DSLContext dsl) {
        super(dsl, INFO_SOURCE);
    }

    @Override
    protected InfoSourceDRO toDRO(InfoSourceRecord record) {
        return new InfoSourceDRO(record.getId(), record.getKey(), record.getName(), record.getActive());
    }

    @Override
    protected void create(InfoSourceDWO object, InfoSourceRecord record) {
        record.setName(object.name());
        record.setActive(object.active());
    }

    @Override
    protected void update(InfoSourceDWO object, InfoSourceRecord record) {
        record.setActive(object.active());
    }

    public Optional<InfoSourceDRO> findByName(String name) {
        return find(INFO_SOURCE.NAME.eq(name));
    }

    public int countByActive() {
        return count(INFO_SOURCE.ACTIVE.eq(true));
    }
}

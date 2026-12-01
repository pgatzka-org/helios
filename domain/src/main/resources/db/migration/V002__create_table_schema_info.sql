CREATE TABLE schema_info
(
    id             BIGINT       NOT NULL GENERATED ALWAYS AS IDENTITY,
    key            UUID         NOT NULL DEFAULT uuidv7(),
    name           VARCHAR(255) NOT NULL,
    info_source_id BIGINT       NOT NULL,
    timestamp      timestamp    not null,
    CONSTRAINT pk_schema_info__id PRIMARY KEY (id),
    CONSTRAINT uk_schema_info__key UNIQUE (key),
    CONSTRAINT uk_schema_info__info_source_id__name UNIQUE (info_source_id, name),
    CONSTRAINT fk_schema_info__info_source_id FOREIGN KEY (info_source_id) REFERENCES info_source (id)
);
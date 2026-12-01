CREATE TABLE table_info
(
    id             BIGINT       NOT NULL GENERATED ALWAYS AS IDENTITY,
    key            UUID         NOT NULL DEFAULT uuidv7(),
    name           VARCHAR(255) NOT NULL,
    schema_info_id BIGINT       NOT NULL,
    timestamp      timestamp    not null,
    CONSTRAINT pk_table_info__id PRIMARY KEY (id),
    CONSTRAINT uk_table_info__key UNIQUE (key),
    constraint uk_table_info__schema_info_id__name unique (schema_info_id, name),
    CONSTRAINT fk_table_info__schema_info_id FOREIGN KEY (schema_info_id) REFERENCES schema_info (id)
);
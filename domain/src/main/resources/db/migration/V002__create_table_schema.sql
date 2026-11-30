CREATE TABLE schema
(
    id             BIGINT       NOT NULL GENERATED ALWAYS AS IDENTITY,
    key            UUID         NOT NULL DEFAULT uuidv7(),
    name           VARCHAR(255) NOT NULL,
    info_source_id BIGINT       NOT NULL,
    CONSTRAINT pk_schema__id PRIMARY KEY (id),
    CONSTRAINT uk_schema__key UNIQUE (key),
    CONSTRAINT fk_schema__info_source_if FOREIGN KEY (info_source_id) REFERENCES info_source (id)
);
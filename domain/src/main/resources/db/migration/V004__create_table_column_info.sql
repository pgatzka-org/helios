CREATE TABLE column_info
(
    id            BIGINT       NOT NULL GENERATED ALWAYS AS IDENTITY,
    key           UUID         NOT NULL DEFAULT uuidv7(),
    name          VARCHAR(255) NOT NULL,
    table_info_id BIGINT       NOT NULL,
    type          varchar(255) not null,
    nullable      boolean      not null,
    precision     integer,
    length        integer,
    timestamp      timestamp    not null,
    CONSTRAINT pk_column_info__id PRIMARY KEY (id),
    CONSTRAINT uk_column_info__key UNIQUE (key),
    constraint uk_column_info__table_info_id__name unique (table_info_id, name),
    CONSTRAINT fk_column_info__table_info_id FOREIGN KEY (table_info_id) REFERENCES table_info (id)
);
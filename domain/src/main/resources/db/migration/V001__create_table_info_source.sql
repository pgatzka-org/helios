CREATE TABLE info_source
(
    id     BIGINT       NOT NULL GENERATED ALWAYS AS IDENTITY,
    key    UUID         NOT NULL DEFAULT uuidv7(),
    name   VARCHAR(255) NOT NULL,
    active BOOLEAN      NOT NULL,
    CONSTRAINT pk_info_source__id PRIMARY KEY (id),
    CONSTRAINT uk_info_source__key UNIQUE (key),
    CONSTRAINT uk_info_source__name UNIQUE (name)
);

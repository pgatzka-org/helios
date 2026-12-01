SELECT TRIM(schemata.schema_name) AS name
FROM information_schema.schemata schemata
ORDER BY schemata.schema_name;
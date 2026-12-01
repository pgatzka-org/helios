select trim(tables.table_schema) as schema_name,
       trim(tables.table_name)   as name
from information_schema.tables tables
where tables.table_type = 'BASE TABLE';
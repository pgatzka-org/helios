select tables.table_schema as schema_name,
       tables.table_name   as name
from information_schema.tables tables
where tables.table_type = 'BASE TABLE'
order by tables.table_schema, tables.table_name;
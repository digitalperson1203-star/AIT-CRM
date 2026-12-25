#!/bin/sh
# Run in the PostgreSQL container as a role allowed to create a temporary database.
set -eu
: "${PGUSER:?Set PGUSER}" "${PGDATABASE:?Set PGDATABASE}"
umask 077
name="ait_verify_$(date +%s)_$$"
dump=$(mktemp)
trap 'rm -f "$dump"' EXIT
pg_dump -Fc -f "$dump" "$PGDATABASE"
createdb "$name"
trap 'dropdb "$name"; rm -f "$dump"' EXIT
pg_restore --exit-on-error --no-owner --no-privileges -d "$name" "$dump"
for table in staff deals audit submissions handoff targets prospects collateral leaflet_links prospect_shares flyway_schema_history; do
 query="select count(*),md5(coalesce(string_agg(md5(row_to_json(t)::text),'' order by md5(row_to_json(t)::text)),'')) from $table t"
 source_result=$(psql -XAt -v ON_ERROR_STOP=1 -d "$PGDATABASE" -c "$query")
 restored=$(psql -XAt -v ON_ERROR_STOP=1 -d "$name" -c "$query")
 test "$source_result" = "$restored" || { echo "Mismatch in $table. Check for concurrent writes."; exit 1; }
 echo "Verified $table"
done


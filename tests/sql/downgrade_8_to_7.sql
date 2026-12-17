-- Manual data downgrade from Room schema v8 to the v7 shape.
-- The app does not run this automatically. The supported user rollback path is to
-- reinstall the v7 app and restore a v7 backup.
-- v7 health_notes has no separate title, notes or done columns: the title (and notes,
-- when present) are folded back into a "[Vet] " prefixed note, and done state is dropped.
-- Room's v8 identity table is dropped too, so the v7 app validates the v7 schema and
-- writes the v7 identity hash when it opens the downgraded database.

BEGIN;

INSERT INTO health_notes (strayId, timeMillis, note)
SELECT strayId,
       dateMillis,
       '[Vet] ' || CASE
           WHEN TRIM(notes) = '' THEN title
           ELSE title || ' - ' || notes
       END
FROM stray_vet_records
ORDER BY id;

DROP TABLE stray_vet_records;
DROP TABLE IF EXISTS room_master_table;

PRAGMA user_version = 7;

COMMIT;

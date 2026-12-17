"""Replay Room migration SQL using SQLite with foreign keys enabled."""
import json
from contextlib import contextmanager
from pathlib import Path
import re
import sqlite3
import unittest

APP = Path(__file__).resolve().parents[1] / "app"
SCHEMAS = APP / "schemas/com.kucingkita.app.data.AppDb"
DB_SOURCE = APP / "src/main/java/com/kucingkita/app/data/Db.kt"
DOWNGRADE_SQL = Path(__file__).resolve().parent / "sql/downgrade_8_to_7.sql"
STRING = r'"(?:[^"\\]|\\.)*"'


@contextmanager
def database(version, path=":memory:"):
    db = sqlite3.connect(path, isolation_level=None)
    try:
        db.execute("PRAGMA foreign_keys=ON")
        schema = json.loads((SCHEMAS / f"{version}.json").read_text())
        for table in schema["database"]["entities"]:
            for entry in [table, *table.get("indices", [])]:
                db.execute(entry["createSql"].replace("${TABLE_NAME}", table["tableName"]))
        db.execute(f"PRAGMA user_version = {version}")
        yield db
    finally:
        db.close()


def migration_statements(old, new):
    source = DB_SOURCE.read_text()
    marker = f"val MIGRATION_{old}_{new}_SQL"
    if marker in source:
        block = source.split(marker, 1)[1].split("listOf(", 1)[1].split("\n)", 1)[0]
        return [json.loads(s) for s in re.findall(STRING, block)]
    body = source.split(f"val MIGRATION_{old}_{new} =", 1)[1].split("\n}", 1)[0]
    expressions = re.findall(rf"db\.execSQL\(\s*((?:{STRING}\s*(?:\+\s*)?)+)\)", body)
    assert expressions
    return ["".join(json.loads(s) for s in re.findall(STRING, expression)) for expression in expressions]


def migrate(db, old, new):
    db.execute("BEGIN")
    try:
        for statement in migration_statements(old, new):
            db.execute(statement)
        db.execute(f"PRAGMA user_version = {new}")
        db.execute("COMMIT")
    except Exception:
        db.execute("ROLLBACK")
        raise


class MigrationTests(unittest.TestCase):
    def assert_schema(self, db, version):
        with database(version) as expected:
            expected_tables = sorted(
                row[0] for row in expected.execute(
                    "SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%'"
                )
            )
            actual_tables = sorted(
                row[0] for row in db.execute(
                    "SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%'"
                )
            )
            self.assertEqual(actual_tables, expected_tables)
            for table in expected_tables:
                for pragma, start in [("table_info", 1), ("foreign_key_list", 2), ("index_list", 1)]:
                    sql = f"PRAGMA {pragma}({table})"
                    self.assertEqual(sorted(r[start:] for r in expected.execute(sql)),
                                     sorted(r[start:] for r in db.execute(sql)), (table, pragma))
        self.assertEqual(db.execute("PRAGMA user_version").fetchone(), (version,))
        self.assertEqual(db.execute("PRAGMA foreign_key_check").fetchall(), [])
        self.assertEqual(db.execute("PRAGMA integrity_check").fetchone(), ("ok",))

    def test_legacy_feeding_preserves_history_with_or_without_spot(self):
        for case, legacy, expected in [("valid", 1, 1), ("deleted", 2, None),
                                        ("missing", 999, None), ("null", None, None)]:
            with self.subTest(case=case), database(4) as db:
                db.execute("INSERT INTO spots VALUES (1,'Existing','Area'),(2,'Deleted','Area')")
                db.execute("INSERT INTO strays VALUES (3,'Cat','photo.jpg','',?,1,50,'','')", (legacy,))
                db.execute("DELETE FROM spots WHERE id=2")
                db.execute("INSERT INTO stray_feedings VALUES (4,3,100,'Food','1')")
                db.execute("INSERT INTO sightings VALUES (5,3,200,'Area','Note')")
                for old in range(4, 8):
                    migrate(db, old, old + 1)
                    self.assert_schema(db, old + 1)
                self.assertEqual(db.execute("SELECT id,spotId,timeMillis,foodType,quantity FROM feed_events").fetchall(),
                                 [(4, expected, 100, "Food", "1")])
                self.assertEqual(db.execute("SELECT feedId,strayId,eating FROM feed_participants").fetchall(), [(4, 3, 1)])
                self.assertEqual(db.execute("SELECT id, timeMillis, note FROM sightings").fetchall(), [(5, 200, "Note")])
                self.assertEqual(db.execute("SELECT spotId,tnrStatus,photoPath FROM strays").fetchall(), [(expected, 4, "photo.jpg")])
                self.assertEqual(db.execute("SELECT spotId FROM cat_spots").fetchall(), [(1,)] if expected else [])

    def test_all_older_supported_schemas_reach_v8(self):
        for version in (1, 2, 3):
            with self.subTest(version=version), database(version) as db:
                db.execute("INSERT INTO cats (id,name,breed,notes) VALUES (1,'Cat','','')")
                for old in range(version, 8):
                    migrate(db, old, old + 1)
                self.assert_schema(db, 8)
                self.assertEqual(db.execute("SELECT id,name,neuterStatus FROM cats").fetchall(), [(1, "Cat", 0)])

    def test_each_older_schema_migrates_to_v8(self):
        for version in range(1, 8):
            with self.subTest(version=version), database(version) as db:
                for old in range(version, 8):
                    migrate(db, old, old + 1)
                self.assert_schema(db, 8)

    def test_upgrade_keeps_existing_rows_and_photo_paths(self):
        with database(5) as db:
            db.execute("INSERT INTO cats (id,name,breed,notes,gender,photoPath) VALUES (1,'Cat','','',0,'owned.jpg')")
            db.execute("INSERT INTO feeding_schedules (id,catId,hour,minute,label,enabled) VALUES (1,1,7,0,'Makan',1)")
            db.execute("INSERT INTO spots (id,name,area,lat,lon,photoPath) VALUES (1,'Spot','Area',3.1,101.7,'spot.jpg')")
            db.execute("INSERT INTO spot_schedules (id,spotId,hour,minute,label) VALUES (1,1,8,0,'Makan')")
            db.execute("INSERT INTO strays (id,name,description,neutered,procedure,clinic,photoPath) VALUES (1,'Stray','',0,'','','stray.jpg')")
            db.execute("INSERT INTO sightings (id,strayId,spotId,timeMillis,place,note,accuracy,photoPath) VALUES (1,1,1,100,'Area','',8.5,'seen.jpg')")
            db.execute("INSERT INTO feed_events (id,spotId,timeMillis,foodType,quantity,unit,photoPath,note) VALUES (1,1,100,'Food','60','g','food.jpg','')")
            db.execute("INSERT INTO feed_participants (id,feedId,strayId,eating) VALUES (1,1,1,0)")
            columns = {}
            for (table,) in db.execute("SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%'"):
                names = ",".join(row[1] for row in db.execute(f"PRAGMA table_info({table})"))
                query = f"SELECT {names} FROM {table}"
                columns[query] = db.execute(query).fetchall()
            for old in range(5, 8):
                migrate(db, old, old + 1)
                self.assert_schema(db, old + 1)
            for query, previous in columns.items():
                self.assertEqual(db.execute(query).fetchall(), previous, query)

    def test_v7_defaults_neuter_status_and_keeps_cat_data(self):
        with database(6) as db:
            db.execute(
                "INSERT INTO cats (id,name,breed,birthDateMillis,notes,gender,photoPath) "
                "VALUES (1,'Luna','Tabby',1000,'Nota',2,'luna.jpg')"
            )
            db.execute("INSERT INTO cats (id,name,breed,notes,gender) VALUES (2,'Tomo','','',0)")
            migrate(db, 6, 7)
            self.assert_schema(db, 7)
            self.assertEqual(
                db.execute(
                    "SELECT id,name,breed,birthDateMillis,notes,gender,photoPath,neuterStatus "
                    "FROM cats ORDER BY id"
                ).fetchall(),
                [(1, "Luna", "Tabby", 1000, "Nota", 2, "luna.jpg", 0), (2, "Tomo", "", None, "", 0, None, 0)],
            )
            db.execute("UPDATE cats SET neuterStatus = 2 WHERE id = 1")
            migrate(db, 7, 8)
            self.assert_schema(db, 8)
            self.assertEqual(db.execute("SELECT id, neuterStatus FROM cats ORDER BY id").fetchall(), [(1, 2), (2, 0)])

    def test_v7_to_v8_moves_legacy_vet_notes_only(self):
        with database(7) as db:
            for stray_id, name in [(1, "Comel"), (2, "Oyen")]:
                db.execute(
                    "INSERT INTO strays (id,name,description,neutered,procedure,clinic) VALUES (?,?,'',0,'','')",
                    (stray_id, name),
                )
            db.executemany(
                "INSERT INTO health_notes (id,strayId,timeMillis,note) VALUES (?,?,?,?)",
                [
                    (1, 1, 1000, "[Vet] Vaksin FVRCP"),
                    (2, 1, 2000, "[Vet]"),
                    (3, 2, 3000, "[Vet]    Ubat cacing   "),
                    (4, 2, 4000, "Kucing kurang makan"),
                    (5, 1, 5000, "[Vet]   "),
                    (6, 2, 6000, "[Vet]Tanpa ruang"),
                ],
            )
            migrate(db, 7, 8)
            self.assert_schema(db, 8)
            self.assertEqual(
                db.execute(
                    "SELECT strayId,title,dateMillis,notes,done FROM stray_vet_records ORDER BY id"
                ).fetchall(),
                [
                    (1, "Vaksin FVRCP", 1000, "", 0),
                    (1, "Rekod vet", 2000, "", 0),
                    (2, "Ubat cacing", 3000, "", 0),
                    (1, "Rekod vet", 5000, "", 0),
                ],
            )
            self.assertEqual(
                db.execute("SELECT id,strayId,timeMillis,note FROM health_notes ORDER BY id").fetchall(),
                [(4, 2, 4000, "Kucing kurang makan"), (6, 2, 6000, "[Vet]Tanpa ruang")],
            )
            self.assertIsNone(
                db.execute(
                    "SELECT 1 FROM stray_vet_records v LEFT JOIN strays s ON s.id = v.strayId WHERE s.id IS NULL LIMIT 1"
                ).fetchone()
            )
            db.execute("DELETE FROM strays WHERE id = 1")
            self.assertEqual(
                db.execute("SELECT strayId,title,dateMillis FROM stray_vet_records").fetchall(),
                [(2, "Ubat cacing", 3000)],
            )
            self.assertEqual(db.execute("PRAGMA foreign_key_check").fetchall(), [])

    def test_failed_v7_to_v8_migration_rolls_back_to_v7(self):
        with database(7) as db:
            db.execute(
                "INSERT INTO strays (id,name,description,neutered,procedure,clinic) VALUES (1,'Comel','',0,'','')"
            )
            db.executemany(
                "INSERT INTO health_notes (id,strayId,timeMillis,note) VALUES (?,?,?,?)",
                [(1, 1, 1000, "[Vet] Vaksin FVRCP"), (2, 1, 2000, "Nota biasa")],
            )
            before = db.execute("SELECT id,strayId,timeMillis,note FROM health_notes ORDER BY id").fetchall()
            with self.assertRaises(sqlite3.IntegrityError):
                db.execute("BEGIN")
                try:
                    for statement in migration_statements(7, 8):
                        db.execute(statement)
                    db.execute("PRAGMA user_version = 8")
                    # Simulate a failure partway through: invalid strayId after the migration statements.
                    db.execute(
                        "INSERT INTO stray_vet_records (strayId,title,dateMillis,notes,done) "
                        "VALUES (999,'Letupan',1,'',0)"
                    )
                    db.execute("COMMIT")
                except Exception:
                    db.execute("ROLLBACK")
                    raise
            self.assertEqual(db.execute("PRAGMA user_version").fetchone(), (7,))
            self.assert_schema(db, 7)
            self.assertEqual(
                db.execute("SELECT id,strayId,timeMillis,note FROM health_notes ORDER BY id").fetchall(),
                before,
            )
            self.assertEqual(
                db.execute("SELECT COUNT(*) FROM sqlite_master WHERE type='table' AND name='stray_vet_records'").fetchone(),
                (0,),
            )
            migrate(db, 7, 8)
            self.assert_schema(db, 8)
            self.assertEqual(db.execute("SELECT title FROM stray_vet_records").fetchall(), [("Vaksin FVRCP",)])

    def test_staged_v7_backup_migration_drops_stale_room_identity(self):
        with database(7) as db:
            db.execute(
                "INSERT INTO strays (id,name,description,neutered,procedure,clinic) VALUES (1,'Comel','',0,'','')"
            )
            db.execute(
                "INSERT INTO health_notes (id,strayId,timeMillis,note) VALUES (1,1,1000,'[Vet] Vaksin FVRCP')"
            )
            db.execute("CREATE TABLE room_master_table (id INTEGER PRIMARY KEY, identity_hash TEXT)")
            db.execute("INSERT INTO room_master_table (id, identity_hash) VALUES (42, 'v7-identity-hash')")
            db.execute("BEGIN")
            try:
                for statement in migration_statements(7, 8):
                    db.execute(statement)
                db.execute("DROP TABLE IF EXISTS room_master_table")
                db.execute("PRAGMA user_version = 8")
                db.execute("COMMIT")
            except Exception:
                db.execute("ROLLBACK")
                raise
            self.assert_schema(db, 8)
            self.assertEqual(
                db.execute("SELECT name FROM sqlite_master WHERE type='table' AND name='room_master_table'").fetchall(),
                [],
            )
            self.assertEqual(
                db.execute("SELECT strayId, title, dateMillis FROM stray_vet_records").fetchall(),
                [(1, "Vaksin FVRCP", 1000)],
            )
            self.assertEqual(db.execute("SELECT COUNT(*) FROM health_notes").fetchone(), (0,))

    def test_downgrade_sql_restores_v7_shape_and_vet_notes(self):
        with database(7) as db:
            db.execute(
                "INSERT INTO strays (id,name,description,neutered,procedure,clinic) "
                "VALUES (1,'Comel','',0,'',''),(2,'Oyen','',0,'','')"
            )
            db.executemany(
                "INSERT INTO health_notes (id,strayId,timeMillis,note) VALUES (?,?,?,?)",
                [
                    (1, 1, 1000, "[Vet] Vaksin FVRCP"),
                    (2, 2, 2000, "[Vet]"),
                    (3, 2, 4000, "Nota biasa"),
                ],
            )
            migrate(db, 7, 8)
            db.execute("CREATE TABLE room_master_table (id INTEGER PRIMARY KEY, identity_hash TEXT)")
            db.execute("INSERT INTO room_master_table (id, identity_hash) VALUES (42, 'v8-identity-hash')")
            db.execute(
                "INSERT INTO stray_vet_records (strayId,title,dateMillis,notes,done) "
                "VALUES (2,'Konsultasi',7000,'RM60',1)"
            )
            db.executescript(DOWNGRADE_SQL.read_text())
            self.assertEqual(db.execute("PRAGMA user_version").fetchone(), (7,))
            self.assert_schema(db, 7)
            self.assertEqual(
                db.execute(
                    "SELECT name FROM sqlite_master WHERE type='table' AND name IN ('stray_vet_records','room_master_table')"
                ).fetchall(),
                [],
            )
            self.assertEqual(
                db.execute("SELECT strayId,timeMillis,note FROM health_notes ORDER BY timeMillis").fetchall(),
                [
                    (1, 1000, "[Vet] Vaksin FVRCP"),
                    (2, 2000, "[Vet] Rekod vet"),
                    (2, 4000, "Nota biasa"),
                    (2, 7000, "[Vet] Konsultasi - RM60"),
                ],
            )

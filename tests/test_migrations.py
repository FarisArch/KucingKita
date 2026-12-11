"""Replay Room migration SQL using SQLite with foreign keys enabled."""
import json
from pathlib import Path
import re
import sqlite3
import unittest

APP = Path(__file__).resolve().parents[1] / "app"
SCHEMAS = APP / "schemas/com.kucingkita.app.data.AppDb"
DB_SOURCE = APP / "src/main/java/com/kucingkita/app/data/Db.kt"
STRING = r'"(?:[^"\\]|\\.)*"'


def database(version, path=":memory:"):
    db = sqlite3.connect(path)
    db.execute("PRAGMA foreign_keys=ON")
    schema = json.loads((SCHEMAS / f"{version}.json").read_text())
    for table in schema["database"]["entities"]:
        for entry in [table, *table.get("indices", [])]:
            db.execute(entry["createSql"].replace("${TABLE_NAME}", table["tableName"]))
    return db


def migrate(db, old, new):
    source = DB_SOURCE.read_text().split(f"val MIGRATION_{old}_{new} =", 1)[1]
    source = source.split("\n}", 1)[0]
    expressions = re.findall(rf"db\.execSQL\(\s*((?:{STRING}\s*(?:\+\s*)?)+)\)", source)
    assert expressions
    with db:
        for expression in expressions:
            db.execute("".join(json.loads(s) for s in re.findall(STRING, expression)))


class MigrationTests(unittest.TestCase):
    def assert_schema(self, db, version):
        with database(version) as expected:
            tables = expected.execute("SELECT name FROM sqlite_master WHERE type='table'").fetchall()
            for (table,) in tables:
                for pragma, start in [("table_info", 1), ("foreign_key_list", 2), ("index_list", 1)]:
                    sql = f"PRAGMA {pragma}({table})"
                    self.assertEqual(sorted(r[start:] for r in expected.execute(sql)),
                                     sorted(r[start:] for r in db.execute(sql)), (table, pragma))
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
                migrate(db, 4, 5)
                self.assert_schema(db, 5)
                migrate(db, 5, 6)
                self.assert_schema(db, 6)
                migrate(db, 6, 7)
                self.assert_schema(db, 7)
                self.assertEqual(db.execute("SELECT id,spotId,timeMillis,foodType,quantity FROM feed_events").fetchall(),
                                 [(4, expected, 100, "Food", "1")])
                self.assertEqual(db.execute("SELECT feedId,strayId,eating FROM feed_participants").fetchall(), [(4, 3, 1)])
                self.assertEqual(db.execute("SELECT id, timeMillis, note FROM sightings").fetchall(), [(5, 200, "Note")])
                self.assertEqual(db.execute("SELECT spotId,tnrStatus,photoPath FROM strays").fetchall(), [(expected, 4, "photo.jpg")])
                self.assertEqual(db.execute("SELECT spotId FROM cat_spots").fetchall(), [(1,)] if expected else [])

    def test_all_older_supported_schemas_reach_v7(self):
        for version in (1, 2, 3):
            with self.subTest(version=version), database(version) as db:
                db.execute("INSERT INTO cats (id,name,breed,notes) VALUES (1,'Cat','','')")
                for old in range(version, 7):
                    migrate(db, old, old + 1)
                self.assert_schema(db, 7)
                self.assertEqual(db.execute("SELECT id,name,neuterStatus FROM cats").fetchall(), [(1, "Cat", 0)])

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
            migrate(db, 5, 6)
            self.assert_schema(db, 6)
            migrate(db, 6, 7)
            self.assert_schema(db, 7)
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
            self.assertEqual(db.execute("SELECT neuterStatus FROM cats WHERE id = 1").fetchone(), (2,))

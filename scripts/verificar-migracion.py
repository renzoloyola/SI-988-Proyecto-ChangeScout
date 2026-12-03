"""Verifica el SQL real 6->7 con SQLite y los esquemas exportados por Room.

No abre bases de datos del usuario. Complementa, no sustituye, la prueba Android.
"""
import json
import re
import sqlite3
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SCHEMAS = ROOT / "app/schemas/com.app.changescout.data.local.ChangeScoutDatabase"


def crear(version):
    schema = json.loads((SCHEMAS / f"{version}.json").read_text(encoding="utf-8"))["database"]
    db = sqlite3.connect(":memory:")
    db.execute("PRAGMA foreign_keys = ON")
    for entity in schema["entities"]:
        table = entity["tableName"]
        db.execute(entity["createSql"].replace("${TABLE_NAME}", table))
        for index in entity["indices"]:
            db.execute(index["createSql"].replace("${TABLE_NAME}", table))
    return db, schema


def estructura(db, table):
    return {
        "columns": db.execute(f"PRAGMA table_info({table})").fetchall(),
        "foreign_keys": db.execute(f"PRAGMA foreign_key_list({table})").fetchall(),
        "indices": sorted(row[1:] for row in db.execute(f"PRAGMA index_list({table})")),
    }


def main():
    migrated, schema = crear(6)
    expected, _ = crear(7)
    for entity in schema["entities"]:
        values = {}
        for field in entity["fields"]:
            name = field["columnName"]
            values[name] = (1 if field["affinity"] in ("INTEGER", "REAL") else "fixture") if field.get("notNull", False) else None
        values["usuarioId"] = "fixture-user"
        columns = ",".join(values)
        placeholders = ",".join("?" for _ in values)
        migrated.execute(f"INSERT INTO {entity['tableName']} ({columns}) VALUES ({placeholders})", tuple(values.values()))
    before = {e["tableName"]: migrated.execute(f"SELECT * FROM {e['tableName']}").fetchall() for e in schema["entities"]}
    source = (ROOT / "app/src/main/java/com/app/changescout/data/local/MigracionesBaseDatosChangeScout.kt").read_text(encoding="utf-8")
    block = source.split("val MIGRATION_6_7 =", 1)[1].split("val MIGRATION_", 1)[0]
    statements = re.findall(r'db\.execSQL\("([^"]+)"\)', block)
    assert len(statements) == 2, "Revisar el verificador si cambia la migracion"
    with migrated:
        for statement in statements:
            migrated.execute(statement)
    for entity in schema["entities"]:
        table = entity["tableName"]
        assert estructura(migrated, table) == estructura(expected, table), table
        columns = ",".join(f["columnName"] for f in entity["fields"])
        assert migrated.execute(f"SELECT {columns} FROM {table}").fetchall() == before[table]
    assert migrated.execute("PRAGMA foreign_key_check").fetchall() == []
    assert migrated.execute("SELECT huellaFicha, contextoMercado FROM evaluaciones_comerciales").fetchone() == (None, None)
    print("OK: migracion 6->7 conserva productos, lecturas, indices y claves foraneas; coincide con el esquema Room 7.")


if __name__ == "__main__":
    main()

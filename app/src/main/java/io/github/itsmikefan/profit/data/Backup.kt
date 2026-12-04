package io.github.itsmikefan.profit.data

import android.database.Cursor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStream

/**
 * One JSON file with every user table. Rows keep their UUIDs, so an import can replace everything
 * or merge (rows with the same id are overwritten, the rest kept).
 */
object Backup {
    const val FORMAT = "profit-backup"

    /** Every table except the FTS index, which Room's triggers rebuild from Food. Parents first. */
    val TABLES = listOf(
        "Exercise", "Plan", "PlanDay", "PlannedExercise", "WeekRule",
        "WorkoutSession", "SessionExercise", "SetEntry", "ExercisePhoto",
        "Food", "FoodUnit", "Recipe", "RecipeIngredient", "Meal", "MealItem",
        "FoodLogEntry", "DailyTarget", "BodyWeight", "BodyMeasure", "Reminder",
    )

    class Invalid(message: String) : Exception(message)

    /** Validates a backup and returns rows per table, so the user sees counts before applying. */
    fun summary(json: JSONObject, schemaVersion: Int): Map<String, Int> {
        if (json.optString("format") != FORMAT) throw Invalid("Not a ProFit backup")
        val schema = json.optInt("schema", -1)
        if (schema < 1 || schema > schemaVersion) throw Invalid("Backup is from a newer app version (schema $schema)")
        val tables = json.optJSONObject("tables") ?: throw Invalid("Backup has no tables")
        return TABLES.associateWith { t ->
            val rows = tables.optJSONArray(t) ?: return@associateWith 0
            (0 until rows.length()).forEach { i ->
                if (rows.optJSONObject(i)?.optString("id").isNullOrEmpty()) throw Invalid("$t row ${i + 1} has no id")
            }
            rows.length()
        }
    }

    /** [settings] holds app preferences (e.g. the theme) that live outside the database. */
    suspend fun export(db: ProFitDatabase, out: OutputStream, settings: JSONObject = JSONObject()) = withContext(Dispatchers.IO) {
        val sql = db.openHelper.readableDatabase
        val tables = JSONObject()
        TABLES.forEach { t ->
            val rows = JSONArray()
            sql.query("SELECT * FROM \"$t\"").use { c ->
                while (c.moveToNext()) {
                    val row = JSONObject()
                    for (i in 0 until c.columnCount) row.put(c.getColumnName(i), value(c, i))
                    rows.put(row)
                }
            }
            tables.put(t, rows)
        }
        val json = JSONObject()
            .put("format", FORMAT)
            .put("schema", sql.version)
            .put("exportedAt", System.currentTimeMillis())
            .put("tables", tables)
            .put("settings", settings)
        out.bufferedWriter().use { it.write(json.toString()) }
    }

    /** Applies a backup that passed [summary]. All or nothing: one transaction. */
    suspend fun import(db: ProFitDatabase, json: JSONObject, replace: Boolean) = withContext(Dispatchers.IO) {
        val tables = json.getJSONObject("tables")
        db.runInTransaction {
            val sql = db.openHelper.writableDatabase
            // Foreign keys are checked at commit, so table order and wiped parents don't matter mid-way.
            sql.execSQL("PRAGMA defer_foreign_keys = ON")
            if (replace) TABLES.reversed().forEach { sql.execSQL("DELETE FROM \"$it\"") }
            TABLES.forEach { t ->
                val rows = tables.optJSONArray(t) ?: return@forEach
                val local = columns(sql, t)
                for (i in 0 until rows.length()) {
                    val row = rows.getJSONObject(i)
                    // Only columns this app version knows; missing ones fall back to the table defaults.
                    val cols = row.keys().asSequence().filter { it in local }.toList()
                    val args = cols.map { row.get(it).takeUnless { v -> v == JSONObject.NULL } }
                    val names = cols.joinToString { "\"$it\"" }
                    val updated = sql.compileStatement(
                        "UPDATE \"$t\" SET ${cols.joinToString { "\"$it\" = ?" }} WHERE id = ?",
                    ).use { bind(it, args + row.getString("id")); it.executeUpdateDelete() }
                    if (updated == 0) {
                        // IGNORE: a row clashing on another unique key (e.g. one weight per date) keeps the local one.
                        sql.compileStatement("INSERT OR IGNORE INTO \"$t\" ($names) VALUES (${cols.joinToString { "?" }})")
                            .use { bind(it, args); it.executeInsert() }
                    }
                }
            }
        }
    }

    private fun columns(sql: androidx.sqlite.db.SupportSQLiteDatabase, table: String): Set<String> =
        sql.query("PRAGMA table_info(\"$table\")").use { c ->
            buildSet { while (c.moveToNext()) add(c.getString(c.getColumnIndexOrThrow("name"))) }
        }

    private fun bind(s: androidx.sqlite.db.SupportSQLiteStatement, args: List<Any?>) {
        args.forEachIndexed { i, v ->
            val at = i + 1
            when (v) {
                null -> s.bindNull(at)
                is Int -> s.bindLong(at, v.toLong())
                is Long -> s.bindLong(at, v)
                is Boolean -> s.bindLong(at, if (v) 1 else 0)
                is Number -> s.bindDouble(at, v.toDouble())
                else -> s.bindString(at, v.toString())
            }
        }
    }

    private fun value(c: Cursor, i: Int): Any = when (c.getType(i)) {
        Cursor.FIELD_TYPE_NULL -> JSONObject.NULL
        Cursor.FIELD_TYPE_INTEGER -> c.getLong(i)
        Cursor.FIELD_TYPE_FLOAT -> c.getDouble(i)
        else -> c.getString(i)
    }
}

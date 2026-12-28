package app.flowtype.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class Dictation(
    val id: Long,
    val createdAt: Long,
    val raw: String,
    val text: String,
    val app: String?,
)

/**
 * Local dictation history in SQLite. Never leaves the phone.
 *
 * Plain [SQLiteOpenHelper] rather than Room: there is one table and a handful of queries, so
 * an annotation processor and its version matching are not worth it.
 */
class HistoryStore(context: Context) : SQLiteOpenHelper(context, "history.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE dictation (id INTEGER PRIMARY KEY AUTOINCREMENT, created_at INTEGER NOT NULL, " +
                "raw TEXT NOT NULL, text TEXT NOT NULL, app TEXT)",
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    fun add(raw: String, text: String, app: String?, now: Long = System.currentTimeMillis()): Long {
        val values = ContentValues().apply {
            put("created_at", now)
            put("raw", raw)
            put("text", text)
            put("app", app)
        }
        val id = writableDatabase.insert("dictation", null, values)
        writableDatabase.execSQL(
            "DELETE FROM dictation WHERE id NOT IN (SELECT id FROM dictation ORDER BY id DESC LIMIT $LIMIT)",
        )
        return id
    }

    fun update(id: Long, text: String) {
        writableDatabase.update("dictation", ContentValues().apply { put("text", text) }, "id = ?", arrayOf("$id"))
    }

    fun recent(query: String = ""): List<Dictation> {
        val escaped = query.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")
        return readableDatabase.query(
            "dictation",
            arrayOf("id", "created_at", "raw", "text", "app"),
            if (query.isBlank()) null else "text LIKE ? ESCAPE '\\'",
            if (query.isBlank()) null else arrayOf("%$escaped%"),
            null, null, "id DESC", "200",
        ).use { c ->
            buildList {
                while (c.moveToNext()) add(Dictation(c.getLong(0), c.getLong(1), c.getString(2), c.getString(3), c.getString(4)))
            }
        }
    }

    fun delete(id: Long) {
        writableDatabase.delete("dictation", "id = ?", arrayOf("$id"))
    }

    fun clear() {
        writableDatabase.delete("dictation", null, null)
    }

    private companion object {
        const val LIMIT = 500
    }
}

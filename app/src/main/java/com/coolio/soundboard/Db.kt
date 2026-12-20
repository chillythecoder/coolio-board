package com.coolio.soundboard

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class Sound(
    val id: Long,
    val name: String,
    val audioFile: String,
    val originalName: String,
    val imageFile: String?,
    val volume: Float,
    val categoryId: Long?
)

data class Category(val id: Long, val name: String)

class Db(ctx: Context) : SQLiteOpenHelper(ctx.applicationContext, "coolio.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE categories(id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL)")
        db.execSQL(
            "CREATE TABLE sounds(id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, " +
                "audio_file TEXT NOT NULL, original_name TEXT NOT NULL DEFAULT '', image_file TEXT, " +
                "volume REAL NOT NULL DEFAULT 1.0, category_id INTEGER, created INTEGER NOT NULL DEFAULT 0)"
        )
        db.execSQL("CREATE INDEX idx_sounds_cat ON sounds(category_id)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {}

    // ---- categories ----
    fun categories(): List<Category> {
        val out = ArrayList<Category>()
        readableDatabase.query("categories", null, null, null, null, null, "name COLLATE NOCASE ASC").use { c ->
            while (c.moveToNext()) out.add(Category(c.getLong(c.getColumnIndexOrThrow("id")), c.getString(c.getColumnIndexOrThrow("name"))))
        }
        return out
    }

    fun addCategory(name: String): Long {
        val v = ContentValues().apply { put("name", name) }
        return writableDatabase.insert("categories", null, v)
    }

    fun renameCategory(id: Long, name: String) {
        val v = ContentValues().apply { put("name", name) }
        writableDatabase.update("categories", v, "id = ?", arrayOf(id.toString()))
    }

    /** Sounds in the deleted category are kept and appear only under All Sounds. */
    fun deleteCategory(id: Long) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val v = ContentValues().apply { putNull("category_id") }
            db.update("sounds", v, "category_id = ?", arrayOf(id.toString()))
            db.delete("categories", "id = ?", arrayOf(id.toString()))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    // ---- sounds ----
    private fun escapeLike(s: String) = s.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")

    private fun read(c: Cursor): Sound {
        val img = c.getColumnIndexOrThrow("image_file")
        val cat = c.getColumnIndexOrThrow("category_id")
        return Sound(
            id = c.getLong(c.getColumnIndexOrThrow("id")),
            name = c.getString(c.getColumnIndexOrThrow("name")),
            audioFile = c.getString(c.getColumnIndexOrThrow("audio_file")),
            originalName = c.getString(c.getColumnIndexOrThrow("original_name")) ?: "",
            imageFile = if (c.isNull(img)) null else c.getString(img),
            volume = c.getFloat(c.getColumnIndexOrThrow("volume")),
            categoryId = if (c.isNull(cat)) null else c.getLong(cat)
        )
    }

    fun sounds(categoryId: Long?, query: String): List<Sound> {
        val where = ArrayList<String>()
        val args = ArrayList<String>()
        if (categoryId != null) {
            where.add("category_id = ?")
            args.add(categoryId.toString())
        }
        if (query.isNotBlank()) {
            where.add("name LIKE ? ESCAPE '\\'")
            args.add("%" + escapeLike(query.trim()) + "%")
        }
        val out = ArrayList<Sound>()
        readableDatabase.query(
            "sounds", null,
            if (where.isEmpty()) null else where.joinToString(" AND "),
            if (args.isEmpty()) null else args.toTypedArray(),
            null, null, "name COLLATE NOCASE ASC"
        ).use { c -> while (c.moveToNext()) out.add(read(c)) }
        return out
    }

    fun sound(id: Long): Sound? {
        val result = readableDatabase.query("sounds", null, "id = ?", arrayOf(id.toString()), null, null, null)
            .use { c -> if (c.moveToFirst()) read(c) else null }
        return result
    }

    fun countSounds(): Int {
        val n = readableDatabase.rawQuery("SELECT COUNT(*) FROM sounds", null)
            .use { c -> if (c.moveToFirst()) c.getInt(0) else 0 }
        return n
    }

    fun insertSound(name: String, audioFile: String, originalName: String, categoryId: Long?): Long {
        val v = ContentValues().apply {
            put("name", name)
            put("audio_file", audioFile)
            put("original_name", originalName)
            put("volume", 1.0f)
            if (categoryId == null) putNull("category_id") else put("category_id", categoryId)
            put("created", System.currentTimeMillis())
        }
        return writableDatabase.insert("sounds", null, v)
    }

    private fun updateSound(id: Long, v: ContentValues) {
        writableDatabase.update("sounds", v, "id = ?", arrayOf(id.toString()))
    }

    fun updateName(id: Long, name: String) = updateSound(id, ContentValues().apply { put("name", name) })

    fun updateVolume(id: Long, volume: Float) = updateSound(id, ContentValues().apply { put("volume", volume) })

    fun updateImage(id: Long, file: String?) = updateSound(id, ContentValues().apply {
        if (file == null) putNull("image_file") else put("image_file", file)
    })

    fun updateAudio(id: Long, file: String, originalName: String) = updateSound(id, ContentValues().apply {
        put("audio_file", file)
        put("original_name", originalName)
    })

    fun updateCategory(id: Long, categoryId: Long?) = updateSound(id, ContentValues().apply {
        if (categoryId == null) putNull("category_id") else put("category_id", categoryId)
    })

    fun deleteSound(id: Long) {
        writableDatabase.delete("sounds", "id = ?", arrayOf(id.toString()))
    }

    fun clearAll() {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("sounds", null, null)
            db.delete("categories", null, null)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }
}

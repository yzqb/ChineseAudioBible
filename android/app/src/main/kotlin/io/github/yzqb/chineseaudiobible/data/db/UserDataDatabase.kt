package io.github.yzqb.chineseaudiobible.data.db

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import io.github.yzqb.chineseaudiobible.data.model.BookmarkItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

class UserDataDatabase(
    context: Context,
    private val bibleDatabase: BibleDatabase
) : SQLiteOpenHelper(context, "user_data.db", null, 1) {

    private val _bookmarks = MutableStateFlow<List<BookmarkItem>>(emptyList())
    val bookmarks: StateFlow<List<BookmarkItem>> = _bookmarks.asStateFlow()

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE bookmarks (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                book_id INTEGER NOT NULL,
                chapter INTEGER NOT NULL,
                verse INTEGER NOT NULL,
                created_at INTEGER NOT NULL,
                UNIQUE(book_id, chapter, verse)
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    suspend fun refreshBookmarks() = withContext(Dispatchers.IO) {
        val booksMap = bibleDatabase.getAllBooks().associateBy { it.id }
        val raw = mutableListOf<BookmarkItem>()
        readableDatabase.rawQuery(
            "SELECT id, book_id, chapter, verse, created_at FROM bookmarks ORDER BY created_at DESC",
            null
        ).use { c ->
            while (c.moveToNext()) {
                val bid = c.getInt(1)
                val ch = c.getInt(2)
                val vs = c.getInt(3)
                val b = booksMap[bid]
                val v = bibleDatabase.getVerse(bid, ch, vs)
                raw.add(
                    BookmarkItem(
                        id = c.getLong(0),
                        bookId = bid,
                        chapter = ch,
                        verse = vs,
                        createdAt = c.getLong(4),
                        bookNameSc = b?.nameSc.orEmpty(),
                        bookNameTc = b?.nameTc.orEmpty(),
                        textSc = v?.textSc.orEmpty(),
                        textTc = v?.textTc.orEmpty()
                    )
                )
            }
        }
        _bookmarks.value = raw
    }

    suspend fun toggleBookmark(bookId: Int, chapter: Int, verse: Int): Boolean {
        val added = withContext(Dispatchers.IO) {
            val db = writableDatabase
            val deleted = db.delete(
                "bookmarks",
                "book_id = ? AND chapter = ? AND verse = ?",
                arrayOf(bookId.toString(), chapter.toString(), verse.toString())
            )
            if (deleted > 0) {
                false
            } else {
                val cv = ContentValues().apply {
                    put("book_id", bookId)
                    put("chapter", chapter)
                    put("verse", verse)
                    put("created_at", System.currentTimeMillis())
                }
                db.insertWithOnConflict("bookmarks", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
                true
            }
        }
        refreshBookmarks()
        return added
    }

    suspend fun removeBookmark(id: Long) {
        withContext(Dispatchers.IO) {
            writableDatabase.delete("bookmarks", "id = ?", arrayOf(id.toString()))
        }
        refreshBookmarks()
    }

    suspend fun removeBookmarks(ids: Collection<Long>) {
        if (ids.isEmpty()) return
        withContext(Dispatchers.IO) {
            val placeholders = ids.joinToString(",") { "?" }
            val args = ids.map { it.toString() }.toTypedArray()
            writableDatabase.delete("bookmarks", "id IN ($placeholders)", args)
        }
        refreshBookmarks()
    }

    suspend fun restoreBookmark(item: BookmarkItem) {
        withContext(Dispatchers.IO) {
            val cv = ContentValues().apply {
                put("book_id", item.bookId)
                put("chapter", item.chapter)
                put("verse", item.verse)
                put("created_at", item.createdAt)
            }
            writableDatabase.insertWithOnConflict("bookmarks", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
        }
        refreshBookmarks()
    }
}

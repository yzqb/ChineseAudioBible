package io.github.yzqb.chineseaudiobible.data.db

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import io.github.yzqb.chineseaudiobible.data.model.Book
import io.github.yzqb.chineseaudiobible.data.model.ChapterInfo
import io.github.yzqb.chineseaudiobible.data.model.SearchResult
import io.github.yzqb.chineseaudiobible.data.model.Testament
import io.github.yzqb.chineseaudiobible.data.model.Verse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File

class BibleDatabase(private val context: Context) {

    companion object {
        private const val ASSET_NAME = "bible.db"
        private const val DB_FILE_NAME = "bible_v4.db"
    }

    private val mutex = Mutex()
    @Volatile
    private var db: SQLiteDatabase? = null

    private suspend fun getDb(): SQLiteDatabase {
        db?.let { if (it.isOpen) return it }
        return mutex.withLock {
            db?.let { if (it.isOpen) return it }
            withContext(Dispatchers.IO) {
                val targetFile = context.getDatabasePath(DB_FILE_NAME)
                if (!targetFile.exists() || targetFile.length() < 1_000_000L) {
                    targetFile.parentFile?.mkdirs()
                    // Clean up older DB revisions if present
                    File(targetFile.parentFile, "bible_v1.db").delete()
                    File(targetFile.parentFile, "bible_v2.db").delete()
                    File(targetFile.parentFile, "bible_v3.db").delete()
                    val tmpFile = File(targetFile.parentFile, "$DB_FILE_NAME.tmp")
                    context.assets.open(ASSET_NAME).use { input ->
                        tmpFile.outputStream().use { output ->
                            input.copyTo(output, bufferSize = 64 * 1024)
                        }
                    }
                    if (targetFile.exists()) targetFile.delete()
                    tmpFile.renameTo(targetFile)
                }
                SQLiteDatabase.openDatabase(
                    targetFile.absolutePath,
                    null,
                    SQLiteDatabase.OPEN_READONLY
                ).also { db = it }
            }
        }
    }

    suspend fun getAllBooks(): List<Book> = withContext(Dispatchers.IO) {
        val database = getDb()
        val list = mutableListOf<Book>()
        database.rawQuery(
            "SELECT id, code, testament, name_sc, name_tc, abbr_sc, abbr_tc, chapter_count FROM books ORDER BY id ASC",
            null
        ).use { c ->
            while (c.moveToNext()) {
                list.add(
                    Book(
                        id = c.getInt(0),
                        code = c.getString(1),
                        testament = if (c.getString(2) == "NT") Testament.NT else Testament.OT,
                        nameSc = c.getString(3),
                        nameTc = c.getString(4),
                        abbrSc = c.getString(5),
                        abbrTc = c.getString(6),
                        chapterCount = c.getInt(7)
                    )
                )
            }
        }
        list
    }

    suspend fun getChapterInfo(bookId: Int, chapter: Int): ChapterInfo? = withContext(Dispatchers.IO) {
        val database = getDb()
        database.rawQuery(
            """
            SELECT id, book_id, chapter, audio_file, duration_ms, verse_count,
                   superscription_sc, superscription_tc, superscription_start_ms, superscription_end_ms,
                   section_header_sc, section_header_tc
            FROM chapters
            WHERE book_id = ? AND chapter = ?
            LIMIT 1
            """.trimIndent(),
            arrayOf(bookId.toString(), chapter.toString())
        ).use { c ->
            if (!c.moveToFirst()) return@withContext null
            ChapterInfo(
                id = c.getInt(0),
                bookId = c.getInt(1),
                chapter = c.getInt(2),
                audioFile = c.getString(3),
                durationMs = c.getLong(4),
                verseCount = c.getInt(5),
                superscriptionSc = if (c.isNull(6)) null else c.getString(6),
                superscriptionTc = if (c.isNull(7)) null else c.getString(7),
                superscriptionStartMs = if (c.isNull(8)) null else c.getLong(8),
                superscriptionEndMs = if (c.isNull(9)) null else c.getLong(9),
                sectionHeaderSc = if (c.isNull(10)) null else c.getString(10),
                sectionHeaderTc = if (c.isNull(11)) null else c.getString(11)
            )
        }
    }

    suspend fun getVerses(bookId: Int, chapter: Int): List<Verse> = withContext(Dispatchers.IO) {
        val database = getDb()
        val list = mutableListOf<Verse>()
        database.rawQuery(
            """
            SELECT id, book_id, chapter, verse, verse_label, text_sc, text_tc, rich_sc, rich_tc,
                   is_paragraph_start, is_poetry, stanza_break_before,
                   cross_ref_sc, cross_ref_tc, speaker_sc, speaker_tc,
                   footnotes_sc, footnotes_tc, start_ms, end_ms
            FROM verses
            WHERE book_id = ? AND chapter = ?
            ORDER BY verse ASC
            """.trimIndent(),
            arrayOf(bookId.toString(), chapter.toString())
        ).use { c ->
            while (c.moveToNext()) {
                list.add(
                    Verse(
                        id = c.getInt(0),
                        bookId = c.getInt(1),
                        chapter = c.getInt(2),
                        verse = c.getInt(3),
                        verseLabel = c.getString(4),
                        textSc = c.getString(5),
                        textTc = c.getString(6),
                        richSc = c.getString(7),
                        richTc = c.getString(8),
                        isParagraphStart = c.getInt(9) == 1,
                        isPoetry = c.getInt(10) == 1,
                        stanzaBreakBefore = c.getInt(11) == 1,
                        crossRefSc = if (c.isNull(12)) null else c.getString(12),
                        crossRefTc = if (c.isNull(13)) null else c.getString(13),
                        speakerSc = if (c.isNull(14)) null else c.getString(14),
                        speakerTc = if (c.isNull(15)) null else c.getString(15),
                        footnotesSc = parseJsonStringList(if (c.isNull(16)) null else c.getString(16)),
                        footnotesTc = parseJsonStringList(if (c.isNull(17)) null else c.getString(17)),
                        startMs = c.getLong(18),
                        endMs = c.getLong(19)
                    )
                )
            }
        }
        list
    }

    suspend fun getVerse(bookId: Int, chapter: Int, verse: Int): Verse? = withContext(Dispatchers.IO) {
        getVerses(bookId, chapter).firstOrNull { it.verse == verse }
    }

    suspend fun searchVerses(
        query: String,
        testament: Testament? = null,
        limit: Int = 200
    ): List<SearchResult> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@withContext emptyList()
        val database = getDb()
        val like = "%$trimmed%"
        val sql = buildString {
            append(
                """
                SELECT v.book_id, v.chapter, v.verse, b.name_sc, b.name_tc, v.text_sc, v.text_tc
                FROM verses v
                JOIN books b ON b.id = v.book_id
                WHERE (v.text_sc LIKE ? OR v.text_tc LIKE ?)
                """.trimIndent()
            )
            if (testament != null) {
                append(" AND b.testament = ?")
            }
            append(" ORDER BY v.book_id ASC, v.chapter ASC, v.verse ASC LIMIT ?")
        }
        val args = buildList {
            add(like)
            add(like)
            if (testament != null) add(testament.code)
            add(limit.toString())
        }.toTypedArray()

        val list = mutableListOf<SearchResult>()
        database.rawQuery(sql, args).use { c ->
            while (c.moveToNext()) {
                list.add(
                    SearchResult(
                        bookId = c.getInt(0),
                        chapter = c.getInt(1),
                        verse = c.getInt(2),
                        bookNameSc = c.getString(3),
                        bookNameTc = c.getString(4),
                        textSc = c.getString(5),
                        textTc = c.getString(6)
                    )
                )
            }
        }
        list
    }

    private fun parseJsonStringList(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            List(arr.length()) { idx -> arr.getString(idx) }
        } catch (_: Exception) {
            emptyList()
        }
    }
}

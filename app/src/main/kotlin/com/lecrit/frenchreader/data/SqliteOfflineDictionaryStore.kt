package com.lecrit.frenchreader.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import com.lecrit.frenchreader.model.TranslationResult
import java.io.File

/**
 * 基于 Android 原生只读 SQLite 的 16 万词条离线词典存储：
 * - 首次加载从 assets/french_zh_dict.db 原子解压复制到应用私有数据库目录；
 * - 全程以只读方式按 WITHOUT ROWID 主键精准查询，运行时内存占用极低，规避墨水屏或低内存设备 OOM。
 */
class SqliteOfflineDictionaryStore(context: Context) {

    private val appContext = context.applicationContext

    @Volatile
    private var database: SQLiteDatabase? = null

    fun openIndex(): OfflineDictionaryIndex {
        ensureDatabaseOpen()
        return OfflineDictionaryIndex { key -> queryHeadword(key) }
    }

    @Synchronized
    private fun ensureDatabaseOpen(): SQLiteDatabase {
        database?.takeIf { it.isOpen }?.let { return it }

        val dbFile = appContext.getDatabasePath(LOCAL_DB_NAME)
        if (!dbFile.exists() || dbFile.length() == 0L) {
            unpackAssetToFile(dbFile)
        }

        val opened = try {
            openReadOnlyAndValidate(dbFile)
        } catch (_: SQLiteException) {
            runCatching { dbFile.delete() }
            unpackAssetToFile(dbFile)
            openReadOnlyAndValidate(dbFile)
        }
        database = opened
        return opened
    }

    private fun openReadOnlyAndValidate(dbFile: File): SQLiteDatabase {
        val db = SQLiteDatabase.openDatabase(
            dbFile.absolutePath,
            null,
            SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS
        )
        try {
            db.rawQuery("SELECT 1 FROM entries LIMIT 1", null).use { cursor ->
                if (!cursor.moveToFirst()) {
                    throw SQLiteException("Dictionary database is empty")
                }
            }
            return db
        } catch (e: Throwable) {
            runCatching { db.close() }
            throw if (e is SQLiteException) e else SQLiteException(e.message ?: "Validation failed")
        }
    }

    private fun unpackAssetToFile(targetFile: File) {
        targetFile.parentFile?.mkdirs()
        val tmpFile = File(targetFile.parentFile, "$LOCAL_DB_NAME.tmp")
        if (tmpFile.exists()) {
            tmpFile.delete()
        }

        appContext.assets.open(ASSET_DB_NAME).use { input ->
            tmpFile.outputStream().buffered(BUFFER_SIZE).use { output ->
                input.copyTo(output, BUFFER_SIZE)
                output.flush()
            }
        }

        if (targetFile.exists()) {
            targetFile.delete()
        }
        if (!tmpFile.renameTo(targetFile)) {
            tmpFile.inputStream().use { input ->
                targetFile.outputStream().buffered(BUFFER_SIZE).use { output ->
                    input.copyTo(output, BUFFER_SIZE)
                    output.flush()
                }
            }
            tmpFile.delete()
        }
    }

    private fun queryHeadword(normalizedKey: String): TranslationResult? {
        val db = try {
            ensureDatabaseOpen()
        } catch (_: Throwable) {
            return null
        }

        return try {
            db.rawQuery(
                "SELECT pos, pron, lemma, meaning FROM entries WHERE headword = ? LIMIT 1",
                arrayOf(normalizedKey)
            ).use { cursor ->
                if (!cursor.moveToFirst()) return@use null
                val pos = cursor.getString(0).orEmpty()
                val pron = cursor.getString(1).orEmpty()
                val lemma = cursor.getString(2).orEmpty().ifBlank { normalizedKey }
                val meaning = cursor.getString(3).orEmpty()
                if (meaning.isEmpty()) return@use null
                TranslationResult(
                    lemma = lemma,
                    pos = pos,
                    meaning = meaning,
                    pron = pron,
                    source = "离线词典"
                )
            }
        } catch (_: SQLiteException) {
            null
        }
    }

    companion object {
        private const val ASSET_DB_NAME = "french_zh_dict.db"
        private const val LOCAL_DB_NAME = "french_zh_dict_v1.db"
        private const val BUFFER_SIZE = 64 * 1024
    }
}

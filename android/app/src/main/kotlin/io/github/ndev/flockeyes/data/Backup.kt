package io.github.ndev.flockeyes.data

import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import io.github.ndev.flockeyes.App
import io.github.ndev.flockeyes.BuildConfig
import io.github.ndev.flockeyes.core.Json
import io.github.ndev.flockeyes.debug.DebugLog
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.time.LocalDate
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Everything Flock Eyes keeps, in one file: the herd (with each cow's pictures), the counts and the
 * settings. For moving to a new phone, or keeping a copy. A zip holding the database, the settings and
 * a short description.
 */
object Backup {
    private const val DB = "flockeyes.db"
    private const val SETTINGS = "settings.json"
    private const val INFO = "info.json"

    /** What's in a backup (or on the phone), for the confirmations. */
    class Summary(val cows: Int, val counts: Int, val created: Long, val version: String) {
        fun text(): String = "$cows cow${if (cows == 1) "" else "s"} in the herd, $counts count${if (counts == 1) "" else "s"}"
    }

    fun fileName(): String = "Flock Eyes backup ${LocalDate.now()}.zip"

    private fun count(db: SQLiteDatabase, table: String): Int =
        runCatching { db.rawQuery("SELECT COUNT(*) FROM $table", null).use { c -> if (c.moveToFirst()) c.getInt(0) else 0 } }.getOrDefault(0)

    /** Writes a backup to `out`. Run off the main thread. */
    fun write(app: App, out: OutputStream): Summary {
        val file = app.getDatabasePath(DB)
        val snapshot = File(app.cacheDir, "backup.db")
        // Nothing is written to the herd or the database while it's copied.
        val summary = synchronized(app.herd) {
            synchronized(app.db) {
                app.db.checkpoint()
                file.copyTo(snapshot, overwrite = true)
                val d = app.db.readableDatabase
                Summary(count(d, "cows"), count(d, "counts"), System.currentTimeMillis(), BuildConfig.VERSION_NAME)
            }
        }
        try {
            ZipOutputStream(out.buffered()).use { zip ->
                zip.putNextEntry(ZipEntry(INFO))
                zip.write(
                    Json.write(
                        mapOf(
                            "app" to "FlockEyes", "version" to summary.version, "build" to BuildConfig.VERSION_CODE, "created" to summary.created,
                            "cows" to summary.cows, "counts" to summary.counts,
                        ),
                    ).toByteArray(),
                )
                zip.closeEntry()
                zip.putNextEntry(ZipEntry(SETTINGS))
                zip.write(Json.write(app.prefs.export()).toByteArray())
                zip.closeEntry()
                zip.putNextEntry(ZipEntry(DB))
                snapshot.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        } finally {
            snapshot.delete()
        }
        DebugLog.add("backup", "Backed up: ${summary.text()}")
        return summary
    }

    /** A backup read and checked, ready to restore. */
    class Checked(val db: File, val settings: Map<String, Any?>, val summary: Summary)

    /** Reads a backup into a temporary file and checks it's one of ours. Throws with a readable message if not. */
    fun check(app: App, input: InputStream): Checked {
        val tmp = File(app.cacheDir, "restore.db")
        tmp.delete()
        var settings: Map<String, Any?> = emptyMap()
        var info: Map<String, Any?>? = null
        ZipInputStream(input.buffered()).use { zip ->
            while (true) {
                val e = zip.nextEntry ?: break
                when (e.name) {
                    DB -> tmp.outputStream().use { zip.copyTo(it) }
                    SETTINGS -> settings = runCatching { Json.obj(zip.readBytes().decodeToString()) }.getOrDefault(emptyMap())
                    INFO -> info = runCatching { Json.obj(zip.readBytes().decodeToString()) }.getOrNull()
                }
            }
        }
        require(info?.get("app") == "FlockEyes" && tmp.exists()) { "That isn’t a Flock Eyes backup" }
        val summary = try {
            SQLiteDatabase.openDatabase(tmp.path, null, SQLiteDatabase.OPEN_READONLY).use { d ->
                require(d.version <= app.db.readableDatabase.version) { "That backup is from a newer Flock Eyes. Update the app first." }
                for (t in listOf("cows", "views", "counts", "sightings")) {
                    d.rawQuery("SELECT COUNT(*) FROM $t", null).use { }
                }
                Summary(count(d, "cows"), count(d, "counts"), (info!!["created"] as? Double)?.toLong() ?: 0L, info!!["version"] as? String ?: "?")
            }
        } catch (e: IllegalArgumentException) {
            tmp.delete()
            throw e
        } catch (e: Exception) {
            tmp.delete()
            throw IllegalArgumentException("The backup’s database can’t be read (${e.message})")
        }
        return Checked(tmp, settings, summary)
    }

    private val PARTS = listOf("", "-wal", "-shm", "-journal")

    /** What's on the phone while a backup is put in its place: see [restore]. */
    private fun aside(db: File) = File(db.path + ".before")

    private fun move(from: File, to: File) {
        for (s in PARTS) {
            val f = File(from.path + s)
            val t = File(to.path + s)
            t.delete()
            if (f.exists() && !f.renameTo(t)) throw IOException("couldn’t move ${f.name}")
        }
    }

    private fun remove(db: File) {
        for (s in PARTS) File(db.path + s).delete()
    }

    /**
     * A restore that was cut short (the phone went off, the app was stopped) is undone: what was there
     * before it is put back. Before the database is first opened.
     */
    fun recover(db: File) {
        val old = aside(db)
        if (!old.exists()) return
        runCatching { move(old, db) }
            .onSuccess { DebugLog.add("backup", "A restore was cut short: put back what was there before it") }
            .onFailure { DebugLog.error("backup", "Couldn't put back what was there before a restore", it) }
    }

    /**
     * Replaces everything on the phone with the backup: herd, counts and settings. Counting must be
     * stopped first. Run off the main thread. What was there is kept until the backup has been opened in
     * its place and holds what it should; if anything goes wrong it's put back, and this throws.
     */
    fun restore(app: App, b: Checked) {
        val file = app.getDatabasePath(DB)
        val old = aside(file)
        val fresh = File(file.path + ".new")
        try {
            // The slow part, which a full phone stops: nothing has been touched yet.
            fresh.outputStream().use { out ->
                b.db.inputStream().use { it.copyTo(out) }
                out.fd.sync()
            }
            synchronized(app.herd) {
                synchronized(app.db) {
                    app.db.checkpoint()
                    app.db.close()
                    try {
                        move(file, old)
                        if (!fresh.renameTo(file)) throw IOException("couldn’t put the backup in place")
                        // The next use opens the restored file. (Android puts an empty one in place of a damaged one.)
                        val d = app.db.readableDatabase
                        if (count(d, "cows") != b.summary.cows || count(d, "counts") != b.summary.counts) throw IOException("the backup is damaged")
                    } catch (e: Throwable) {
                        app.db.close()
                        if (old.exists()) {
                            remove(file)
                            move(old, file)
                        }
                        throw e
                    }
                    remove(old)
                }
            }
        } catch (e: Throwable) {
            DebugLog.error("backup", "The restore failed: everything is as it was", e)
            throw e
        } finally {
            fresh.delete()
            b.db.delete()
        }
        app.prefs.import(b.settings)
        app.field.scan.reset()
        app.gate.scan.reset()
        app.store.load()
        app.field.reconfigure()
        app.gate.reconfigure()
        runCatching { app.store.refreshOldLooks() }
        app.dataChanged()
        DebugLog.add("backup", "Restored a backup from ${b.summary.version}: ${b.summary.text()}")
    }

    fun openOut(app: App, uri: Uri): OutputStream = app.contentResolver.openOutputStream(uri) ?: error("couldn’t open the file")

    fun openIn(app: App, uri: Uri): InputStream = app.contentResolver.openInputStream(uri) ?: error("couldn’t open the file")
}

package com.jagica.cellar.backup

import android.content.Context
import android.net.Uri
import com.jagica.cellar.data.Bottle
import com.jagica.cellar.data.CellarRepository
import com.jagica.cellar.data.Drink
import com.jagica.cellar.data.Rack
import com.jagica.cellar.data.Wine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Backup = one .zip file: backup.json (all data) + labels/ (label photos).
 * Restore replaces everything in the app.
 */
object Backup {
    private const val VERSION = 1

    suspend fun export(context: Context, repo: CellarRepository, uri: Uri): String =
        withContext(Dispatchers.IO) {
            val d = repo.dao
            val wines = d.allWines()
            val json = JSONObject()
                .put("version", VERSION)
                .put("exportedAt", System.currentTimeMillis())
                .put("wines", JSONArray(wines.map(::wineJson)))
                .put("racks", JSONArray(d.allRacks().map(::rackJson)))
                .put("bottles", JSONArray(d.allBottles().map(::bottleJson)))
                .put("drinks", JSONArray(d.allDrinks().map(::drinkJson)))

            val out = context.contentResolver.openOutputStream(uri)
                ?: error("Cannot open the backup file")
            var photos = 0
            ZipOutputStream(out.buffered()).use { zip ->
                zip.putNextEntry(ZipEntry("backup.json"))
                zip.write(json.toString(2).toByteArray())
                zip.closeEntry()
                wines.mapNotNull { repo.photoFile(it.photo) }.forEach { f ->
                    zip.putNextEntry(ZipEntry("labels/${f.name}"))
                    f.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                    photos++
                }
            }
            "Saved ${wines.size} wines and $photos label photos."
        }

    suspend fun import(context: Context, repo: CellarRepository, uri: Uri): String =
        withContext(Dispatchers.IO) {
            var json: JSONObject? = null
            val tmp = File(context.cacheDir, "restore").apply { deleteRecursively(); mkdirs() }
            val input = context.contentResolver.openInputStream(uri)
                ?: error("Cannot open the backup file")
            ZipInputStream(input.buffered()).use { zip ->
                while (true) {
                    val e = zip.nextEntry ?: break
                    when {
                        e.name == "backup.json" -> json = JSONObject(zip.readBytes().decodeToString())
                        e.name.startsWith("labels/") && !e.isDirectory -> {
                            val name = File(e.name).name // no path tricks
                            File(tmp, name).outputStream().use { zip.copyTo(it) }
                        }
                    }
                }
            }
            val j = json ?: error("Not a Cellar backup (backup.json missing)")
            val wines = j.getJSONArray("wines").objects().map(::wineFrom)
            val racks = j.getJSONArray("racks").objects().map(::rackFrom)
            val bottles = j.getJSONArray("bottles").objects().map(::bottleFrom)
            val drinks = j.getJSONArray("drinks").objects().map(::drinkFrom)

            repo.replaceAll(wines, racks, bottles, drinks)
            repo.labelsDir.listFiles()?.forEach { it.delete() }
            tmp.listFiles()?.forEach { it.copyTo(File(repo.labelsDir, it.name), overwrite = true) }
            tmp.deleteRecursively()
            "Restored ${wines.size} wines, ${bottles.size} bottles, ${drinks.size} history entries."
        }

    // --- JSON mapping ---
    private fun JSONArray.objects() = (0 until length()).map { getJSONObject(it) }
    private fun JSONObject.intOrNull(k: String) = if (has(k) && !isNull(k)) getInt(k) else null
    private fun JSONObject.longOrNull(k: String) = if (has(k) && !isNull(k)) getLong(k) else null
    private fun JSONObject.doubleOrNull(k: String) = if (has(k) && !isNull(k)) getDouble(k) else null
    private fun JSONObject.str(k: String) = if (has(k) && !isNull(k)) getString(k) else ""
    private fun JSONObject.strOrNull(k: String) = if (has(k) && !isNull(k)) getString(k) else null
    private fun Any?.orNull(): Any = this ?: JSONObject.NULL

    private fun wineJson(w: Wine) = JSONObject()
        .put("id", w.id).put("producer", w.producer).put("name", w.name)
        .put("vintage", w.vintage.orNull()).put("colour", w.colour)
        .put("appellation", w.appellation).put("region", w.region).put("country", w.country)
        .put("grapes", w.grapes).put("drinkFrom", w.drinkFrom.orNull()).put("drinkUntil", w.drinkUntil.orNull())
        .put("price", w.price.orNull()).put("notes", w.notes).put("photo", w.photo.orNull())
        .put("createdAt", w.createdAt)

    private fun wineFrom(o: JSONObject) = Wine(
        id = o.getLong("id"), producer = o.str("producer"), name = o.str("name"),
        vintage = o.intOrNull("vintage"), colour = o.str("colour").ifBlank { "Red" },
        appellation = o.str("appellation"), region = o.str("region"), country = o.str("country"),
        grapes = o.str("grapes"), drinkFrom = o.intOrNull("drinkFrom"), drinkUntil = o.intOrNull("drinkUntil"),
        price = o.doubleOrNull("price"), notes = o.str("notes"), photo = o.strOrNull("photo"),
        createdAt = o.longOrNull("createdAt") ?: System.currentTimeMillis(),
    )

    private fun rackJson(r: Rack) = JSONObject()
        .put("id", r.id).put("name", r.name).put("rows", r.rowCount).put("cols", r.colCount)

    private fun rackFrom(o: JSONObject) =
        Rack(id = o.getLong("id"), name = o.str("name"), rowCount = o.getInt("rows"), colCount = o.getInt("cols"))

    private fun bottleJson(b: Bottle) = JSONObject()
        .put("id", b.id).put("wineId", b.wineId).put("rackId", b.rackId.orNull())
        .put("row", b.slotRow.orNull()).put("col", b.slotCol.orNull()).put("addedAt", b.addedAt)

    private fun bottleFrom(o: JSONObject) = Bottle(
        id = o.getLong("id"), wineId = o.getLong("wineId"), rackId = o.longOrNull("rackId"),
        slotRow = o.intOrNull("row"), slotCol = o.intOrNull("col"),
        addedAt = o.longOrNull("addedAt") ?: System.currentTimeMillis(),
    )

    private fun drinkJson(d: Drink) = JSONObject()
        .put("id", d.id).put("wineId", d.wineId.orNull()).put("wineTitle", d.wineTitle)
        .put("date", d.date).put("rating", d.rating).put("note", d.note)

    private fun drinkFrom(o: JSONObject) = Drink(
        id = o.getLong("id"), wineId = o.longOrNull("wineId"), wineTitle = o.str("wineTitle"),
        date = o.getLong("date"), rating = o.intOrNull("rating") ?: 0, note = o.str("note"),
    )
}

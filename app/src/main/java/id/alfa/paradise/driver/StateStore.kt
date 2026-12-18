// Menyimpan state.json di folder privat app (format: docs/state-json.md). Tulis atomik: .tmp lalu rename.
package id.alfa.paradise.driver

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class StateEntry(
    val sha256: String,
    val size: Long,
    val mtime: Long,
    val type: String,
    val origin: String,
    val uploadedAt: Long = 0,
    val moduleName: String? = null,
    val lastAction: String? = null,
    val lastResult: String? = null,
    val lastErrorStage: String? = null,
    val scriptModules: List<String> = emptyList(),
    /** Waktu (detik epoch) skrip terakhir sukses dijalankan; 0 = belum pernah/tidak diketahui. */
    val lastRunAt: Long = 0,
    /** Jalur /dev atau /proc yang muncul saat berkas ini dimulai (antarmuka driver untuk app lain). */
    val nodes: List<String> = emptyList(),
)

data class Chain(val name: String, val order: List<String>)

class StateStore(dir: File) {
    private val file = File(dir, "state.json")
    var files: MutableMap<String, StateEntry> = mutableMapOf()
        private set
    var chains: MutableList<Chain> = mutableListOf()
        private set

    /** Baca state.json. Berkas rusak dilempar ke pemanggil (dilaporkan sebagai STATE_SYNC). */
    fun load() {
        if (!file.exists()) return
        val root = JSONObject(file.readText())
        val fo = root.optJSONObject("files") ?: JSONObject()
        files = fo.keys().asSequence().associateWith { entryOf(fo.getJSONObject(it)) }.toMutableMap()
        val ca = root.optJSONArray("chains") ?: JSONArray()
        chains = (0 until ca.length()).map { i ->
            val c = ca.getJSONObject(i)
            Chain(c.getString("name"), c.getJSONArray("order").toList())
        }.toMutableList()
    }

    fun save() {
        val fo = JSONObject()
        files.forEach { (k, v) -> fo.put(k, jsonOf(v)) }
        val ca = JSONArray()
        chains.forEach { ca.put(JSONObject().put("name", it.name).put("order", JSONArray(it.order))) }
        val root = JSONObject()
            .put("version", VERSION)
            .put("updatedAt", System.currentTimeMillis() / 1000)
            .put("files", fo)
            .put("chains", ca)
        val tmp = File(file.parentFile, "state.json.tmp")
        tmp.writeText(root.toString(2))
        if (!tmp.renameTo(file)) error("rename state.json.tmp gagal")
    }

    fun put(name: String, e: StateEntry) { files[name] = e }
    fun remove(name: String) { files.remove(name) }

    fun saveChain(order: List<String>) {
        val name = order.joinToString("+") { it.substringBeforeLast('.') }
        chains.removeAll { it.name == name }
        chains.add(Chain(name, order))
    }

    private fun entryOf(o: JSONObject) = StateEntry(
        sha256 = o.optString("sha256"),
        size = o.optLong("size"),
        mtime = o.optLong("mtime"),
        type = o.optString("type"),
        origin = o.optString("origin", "external"),
        uploadedAt = o.optLong("uploadedAt"),
        moduleName = o.optStringOrNull("moduleName"),
        lastAction = o.optStringOrNull("lastAction"),
        lastResult = o.optStringOrNull("lastResult"),
        lastErrorStage = o.optStringOrNull("lastErrorStage"),
        scriptModules = o.optJSONArray("scriptModules")?.toList() ?: emptyList(),
        lastRunAt = o.optLong("lastRunAt"),
        nodes = o.optJSONArray("nodes")?.toList() ?: emptyList(),
    )

    private fun jsonOf(e: StateEntry) = JSONObject()
        .put("sha256", e.sha256).put("size", e.size).put("mtime", e.mtime)
        .put("type", e.type).put("origin", e.origin).put("uploadedAt", e.uploadedAt)
        .put("moduleName", e.moduleName ?: JSONObject.NULL)
        .put("lastAction", e.lastAction ?: JSONObject.NULL)
        .put("lastResult", e.lastResult ?: JSONObject.NULL)
        .put("lastErrorStage", e.lastErrorStage ?: JSONObject.NULL)
        .put("scriptModules", JSONArray(e.scriptModules))
        .put("lastRunAt", e.lastRunAt)
        .put("nodes", JSONArray(e.nodes))

    private fun JSONObject.optStringOrNull(k: String) = if (isNull(k)) null else optString(k).ifBlank { null }
    private fun JSONArray.toList() = (0 until length()).map { getString(it) }

    companion object {
        const val VERSION = 1
    }
}

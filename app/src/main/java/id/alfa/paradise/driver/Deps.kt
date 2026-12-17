// Urutan dependency: pasang (dependency dulu) dan lepas (pemakai dulu), dihitung dari depends= dan kolom "Used by".
package id.alfa.paradise.driver

object Deps {
    /**
     * Input: berkas target, semua berkas hasil scan, modul yang sudah aktif.
     * Output: urutan pasang (dependency dulu, target terakhir), atau null bila ada dependency
     * yang tidak aktif dan tidak tersedia sebagai .ko di /data/local/tmp.
     */
    fun loadOrder(target: DriverFile, files: List<DriverFile>, live: Set<String>): List<DriverFile>? {
        val byModule = files.filter { it.type == FileType.KO && it.info.moduleName != null }
            .associateBy { it.info.moduleName!! }
        val order = mutableListOf<DriverFile>()
        val visiting = mutableSetOf<String>()

        fun visit(f: DriverFile): Boolean {
            val key = f.info.moduleName ?: f.name
            if (order.any { it.name == f.name }) return true
            if (!visiting.add(key)) return false // siklus
            for (dep in f.info.depends) {
                if (dep in live) continue
                val provider = byModule[dep] ?: return false
                if (!visit(provider)) return false
            }
            order += f
            return true
        }
        return if (visit(target)) order else null
    }

    /** Urutan lepas: semua pemakai (rekursif) dulu, lalu [module]. */
    fun unloadOrder(module: String, mods: List<KMod>): List<String> {
        val byName = mods.associateBy { it.name }
        val order = mutableListOf<String>()
        fun visit(m: String) {
            if (m in order) return
            byName[m]?.usedBy?.forEach { visit(it) }
            order += m
        }
        visit(module)
        return order
    }
}

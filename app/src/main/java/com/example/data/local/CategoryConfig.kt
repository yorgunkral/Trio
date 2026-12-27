package com.example.data.local

import org.json.JSONArray
import org.json.JSONObject

data class ManagedCategory(
    val originalName: String,
    val displayName: String,
    val count: Int,
    val isHidden: Boolean,
    val isCustom: Boolean
)

data class CategoryConfig(
    val hidden: Set<String> = emptySet(),
    val renamed: Map<String, String> = emptyMap(),
    val customCategories: List<String> = emptyList(),
    val order: List<String> = emptyList(),
    val categorySortAlpha: Boolean = false
)

object CategoryConfigStore {
    private fun keyFor(playlistId: Long, streamType: StreamType): String =
        "${playlistId}_${streamType.name}"

    fun parseAll(rawJson: String): Map<String, CategoryConfig> {
        if (rawJson.isBlank()) return emptyMap()
        return runCatching {
            val root = JSONObject(rawJson)
            val result = HashMap<String, CategoryConfig>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val obj = root.optJSONObject(k) ?: continue
                val hiddenArr = obj.optJSONArray("hidden")
                val hiddenSet = HashSet<String>()
                if (hiddenArr != null) {
                    for (i in 0 until hiddenArr.length()) {
                        hiddenArr.optString(i).takeIf { it.isNotBlank() }?.let(hiddenSet::add)
                    }
                }
                val renamedObj = obj.optJSONObject("renamed")
                val renamedMap = HashMap<String, String>()
                if (renamedObj != null) {
                    val rKeys = renamedObj.keys()
                    while (rKeys.hasNext()) {
                        val orig = rKeys.next()
                        val custom = renamedObj.optString(orig).trim()
                        if (custom.isNotBlank()) renamedMap[orig] = custom
                    }
                }
                val customArr = obj.optJSONArray("custom")
                val customList = ArrayList<String>()
                if (customArr != null) {
                    for (i in 0 until customArr.length()) {
                        customArr.optString(i).trim().takeIf { it.isNotBlank() }?.let(customList::add)
                    }
                }
                val orderArr = obj.optJSONArray("order")
                val orderList = ArrayList<String>()
                if (orderArr != null) {
                    for (i in 0 until orderArr.length()) {
                        orderArr.optString(i).takeIf { it.isNotBlank() }?.let(orderList::add)
                    }
                }
                result[k] = CategoryConfig(
                    hidden = hiddenSet,
                    renamed = renamedMap,
                    customCategories = customList,
                    order = orderList,
                    categorySortAlpha = obj.optBoolean("sortAlpha", false)
                )
            }
            result
        }.getOrDefault(emptyMap())
    }

    fun encodeAll(map: Map<String, CategoryConfig>): String {
        val root = JSONObject()
        for ((k, cfg) in map) {
            val obj = JSONObject()
            if (cfg.hidden.isNotEmpty()) {
                val arr = JSONArray()
                cfg.hidden.forEach { arr.put(it) }
                obj.put("hidden", arr)
            }
            if (cfg.renamed.isNotEmpty()) {
                val rObj = JSONObject()
                cfg.renamed.forEach { (orig, name) -> rObj.put(orig, name) }
                obj.put("renamed", rObj)
            }
            if (cfg.customCategories.isNotEmpty()) {
                val arr = JSONArray()
                cfg.customCategories.forEach { arr.put(it) }
                obj.put("custom", arr)
            }
            if (cfg.order.isNotEmpty()) {
                val arr = JSONArray()
                cfg.order.forEach { arr.put(it) }
                obj.put("order", arr)
            }
            obj.put("sortAlpha", cfg.categorySortAlpha)
            root.put(k, obj)
        }
        return root.toString()
    }

    fun getConfig(
        allConfigs: Map<String, CategoryConfig>,
        playlistId: Long,
        streamType: StreamType
    ): CategoryConfig {
        if (playlistId <= 0L) return CategoryConfig()
        return allConfigs[keyFor(playlistId, streamType)] ?: CategoryConfig()
    }

    fun updateConfig(
        rawJson: String,
        playlistId: Long,
        streamType: StreamType,
        transform: (CategoryConfig) -> CategoryConfig
    ): String {
        if (playlistId <= 0L) return rawJson
        val map = parseAll(rawJson).toMutableMap()
        val key = keyFor(playlistId, streamType)
        val current = map[key] ?: CategoryConfig()
        map[key] = transform(current)
        return encodeAll(map)
    }

    /**
     * Builds the full managed list (real DB categories + custom categories) applying
     * renames, hidden flags, and custom order / A-Z sorting.
     */
    fun buildManagedList(
        rawCategories: List<CategoryCount>,
        config: CategoryConfig
    ): List<ManagedCategory> {
        val byName = LinkedHashMap<String, ManagedCategory>()
        for (cat in rawCategories) {
            val orig = cat.groupName
            byName[orig] = ManagedCategory(
                originalName = orig,
                displayName = config.renamed[orig]?.ifBlank { orig } ?: orig,
                count = cat.count,
                isHidden = orig in config.hidden,
                isCustom = false
            )
        }
        for (custom in config.customCategories) {
            if (custom !in byName) {
                byName[custom] = ManagedCategory(
                    originalName = custom,
                    displayName = config.renamed[custom]?.ifBlank { custom } ?: custom,
                    count = 0,
                    isHidden = custom in config.hidden,
                    isCustom = true
                )
            }
        }

        if (config.categorySortAlpha) {
            return byName.values.sortedBy { it.displayName.lowercase() }
        }

        if (config.order.isEmpty()) {
            return byName.values.toList()
        }

        val ordered = ArrayList<ManagedCategory>(byName.size)
        val used = HashSet<String>(byName.size)
        for (orig in config.order) {
            val item = byName[orig]
            if (item != null && used.add(orig)) {
                ordered.add(item)
            }
        }
        for ((orig, item) in byName) {
            if (used.add(orig)) ordered.add(item)
        }
        return ordered
    }
}

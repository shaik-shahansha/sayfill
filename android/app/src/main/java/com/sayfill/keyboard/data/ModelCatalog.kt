package com.sayfill.keyboard.data

import android.content.Context
import org.json.JSONObject

data class HelperSpec(
    val key: String,
    val file: String,
    val url: String,
    val mirrorUrl: String,
    val version: Int,
    val sizeBytes: Long,
)

data class PackSpec(
    val id: String,
    val file: String,
    val url: String,
    val mirrorUrl: String,
    val version: Int,
    val sizeBytes: Long,
    val languages: List<String>,
)

data class LocaleSpec(
    val id: String,
    val name: String,
    val englishName: String,
    val pack: String,
    val modelLang: String,
)

class ModelCatalog(
    val tinyasrVersion: Int,
    val upstreamCommit: String,
    val helpers: Map<String, HelperSpec>,
    val packs: Map<String, PackSpec>,
    val packOrder: List<String>,
    val locales: List<LocaleSpec>,
) {
    fun packFor(locale: LocaleSpec): PackSpec = packs.getValue(locale.pack)

    fun locale(id: String): LocaleSpec? = locales.firstOrNull { it.id == id }

    fun localesForPack(packId: String): List<LocaleSpec> = locales.filter { it.pack == packId }

    companion object {
        @Volatile
        private var cached: ModelCatalog? = null

        fun get(context: Context): ModelCatalog {
            cached?.let { return it }
            synchronized(this) {
                cached?.let { return it }
                val loaded = load(context.applicationContext)
                cached = loaded
                return loaded
            }
        }

        private fun load(context: Context): ModelCatalog {
            val text = context.assets.open("models.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
            val root = JSONObject(text)

            val helpers = mutableMapOf<String, HelperSpec>()
            val helpersJson = root.getJSONObject("helpers")
            for (key in helpersJson.keys()) {
                val o = helpersJson.getJSONObject(key)
                helpers[key] = HelperSpec(
                    key = key,
                    file = o.getString("file"),
                    url = o.getString("url"),
                    mirrorUrl = o.optString("mirrorUrl"),
                    version = o.optInt("version", 10),
                    sizeBytes = o.optLong("sizeBytes", 0L),
                )
            }

            val packs = LinkedHashMap<String, PackSpec>()
            val packsJson = root.getJSONArray("packs")
            for (i in 0 until packsJson.length()) {
                val o = packsJson.getJSONObject(i)
                val langArray = o.getJSONArray("languages")
                val languages = ArrayList<String>(langArray.length())
                for (j in 0 until langArray.length()) languages.add(langArray.getString(j))
                val id = o.getString("id")
                packs[id] = PackSpec(
                    id = id,
                    file = o.getString("file"),
                    url = o.getString("url"),
                    mirrorUrl = o.optString("mirrorUrl"),
                    version = o.optInt("version", 10),
                    sizeBytes = o.optLong("sizeBytes", 0L),
                    languages = languages,
                )
            }

            val locales = ArrayList<LocaleSpec>()
            val localesJson = root.getJSONArray("locales")
            for (i in 0 until localesJson.length()) {
                val o = localesJson.getJSONObject(i)
                val id = o.getString("id")
                locales.add(
                    LocaleSpec(
                        id = id,
                        name = o.getString("name"),
                        englishName = o.optString("englishName", id),
                        pack = o.getString("pack"),
                        modelLang = o.getString("modelLang"),
                    )
                )
            }

            return ModelCatalog(
                tinyasrVersion = root.optInt("tinyasrVersion", 10),
                upstreamCommit = root.optString("upstreamCommit"),
                helpers = helpers,
                packs = packs,
                packOrder = packs.keys.toList(),
                locales = locales,
            )
        }
    }
}

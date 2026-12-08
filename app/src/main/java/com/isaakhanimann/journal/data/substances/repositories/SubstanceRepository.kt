/*
 * Copyright (c) 2022. Isaak Hanimann.
 * This file is part of PsychonautWiki Journal.
 *
 * PsychonautWiki Journal is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or (at
 * your option) any later version.
 *
 * PsychonautWiki Journal is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with PsychonautWiki Journal.  If not, see https://www.gnu.org/licenses/gpl-3.0.en.html.
 */

package com.isaakhanimann.journal.data.substances.repositories

import android.content.Context
import com.isaakhanimann.journal.data.substances.AdministrationRoute
import com.isaakhanimann.journal.data.substances.ReleaseForm
import com.isaakhanimann.journal.data.substances.classes.roa.RoaDose
import com.isaakhanimann.journal.ui.tabs.settings.combinations.UserPreferences
import com.isaakhanimann.journal.data.substances.classes.Category
import com.isaakhanimann.journal.data.substances.classes.Substance
import com.isaakhanimann.journal.data.substances.classes.SubstanceFile
import com.isaakhanimann.journal.data.substances.classes.SubstanceReferenceGroup
import com.isaakhanimann.journal.data.substances.classes.SubstanceWithCategories
import com.isaakhanimann.journal.data.substances.parse.CatalogProfiles
import com.isaakhanimann.journal.data.substances.parse.SubstanceParserInterface
import com.isaakhanimann.journal.data.substances.search.DefaultSubstanceSearcher
import com.isaakhanimann.journal.data.substances.search.PinyinSubstanceSearcher
import com.isaakhanimann.journal.data.substances.search.SubstanceSearcher
import com.isaakhanimann.journal.localization.I18n
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

object SubstanceEvents {
    private val _substanceReloadSignal = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val substanceReloadSignal = _substanceReloadSignal.asSharedFlow()

    fun notifySubstanceReload() {
        _substanceReloadSignal.tryEmit(Unit)
    }
}

@Singleton
class SubstanceRepository @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val substanceParser: SubstanceParserInterface,
    userPreferences: UserPreferences
) : SubstanceRepositoryInterface {

    companion object {
        private const val SUBSTANCES_DIR = "substances"
        private const val CATEGORIES_FILE_NAME = "_categories.json"
        private const val ROOT_LANGUAGE_KEY = "root"
        private const val FALLBACK_LANGUAGE_KEY = ROOT_LANGUAGE_KEY
        private const val ZH_CN_LANGUAGE_KEY = "zh_cn"
    }

    private val repositoryScope = CoroutineScope(Dispatchers.Default)
    val personalDoseScales = userPreferences.personalDoseScalesFlow.stateIn(
        repositoryScope, SharingStarted.Eagerly, emptyList()
    )

    fun getEffectiveDose(
        substanceName: String,
        route: AdministrationRoute,
        releaseForm: ReleaseForm? = null,
    ): RoaDose? {
        val personal = personalDoseScales.value.firstOrNull {
            it.substanceName == substanceName && it.route == route
        }
        return personal?.asRoaDose() ?: getSubstance(substanceName)?.getRoa(route, releaseForm)?.roaDose
    }

    @Volatile
    private var needsReload = false

    fun markDirty() {
        // Take the same lock as ensureLanguageLoaded so a reload in progress cannot
        // clear a dirty flag that was set while it was running (lost-update race).
        synchronized(reloadLock) {
            needsReload = true
        }
    }

    @Volatile
    private var substanceFile: SubstanceFile
    @Volatile
    private var loadedLanguageKey: String
    @Volatile
    var searcher: SubstanceSearcher = DefaultSubstanceSearcher()
        private set

    // Serializes lazy reloads: getters may be called from any thread (e.g. IO vs main)
    // and a reload swaps the in-memory substanceFile reference. Substance objects are
    // immutable snapshots, so old references held by the UI stay valid after a swap.
    private val reloadLock = Any()
    private val oyamaCatalog by lazy { readCatalogMetadata("oyama_catalog.json") }
    private val profiles by lazy {
        CatalogProfiles(
            clinical = readCatalogMetadata("clinical_profiles.json"),
            wikiLinks = readCatalogMetadata("psychonautwiki_links.json"),
            identities = readCatalogMetadata("wikidata_identities.json")
        )
    }

    init {
        val languageKey = I18n.getPreferredLanguageKey() ?: I18n.getCurrentLanguageKey()
        substanceFile = loadSubstanceFile(languageKey)
        loadedLanguageKey = languageKey
        updateSearcher(languageKey)
        needsReload = false
        repositoryScope.launch {
            SubstanceEvents.substanceReloadSignal.collect {
                markDirty()
            }
        }
    }

    private fun ensureLanguageLoaded() {
        val languageKey = I18n.getPreferredLanguageKey() ?: I18n.getCurrentLanguageKey()
        if (languageKey == loadedLanguageKey && !needsReload) return
        synchronized(reloadLock) {
            // Re-check inside the lock: another thread may have reloaded meanwhile.
            if (languageKey == loadedLanguageKey && !needsReload) return
            reload(languageKey)
        }
    }

    private fun reload(languageKey: String) {
        substanceFile = loadSubstanceFile(languageKey)
        loadedLanguageKey = languageKey
        updateSearcher(languageKey)
        needsReload = false
    }

    fun updateSearcher(languageKey: String) {
        searcher = when (languageKey.lowercase()) {
            ZH_CN_LANGUAGE_KEY -> PinyinSubstanceSearcher()
            else -> DefaultSubstanceSearcher()
        }
    }

    fun getDisplayName(substanceName: String): String =
        getSubstance(substanceName)?.displayName ?: substanceName

    fun interactionDisplayName(raw: String): String =
        I18n.translateOrDefault(appContext, "interaction_term_" + raw.trim().lowercase(java.util.Locale.ROOT),
            getDisplayName(raw))

    fun isSubstance(substanceName: String): Boolean = getSubstance(substanceName) != null

    fun isCategory(substanceName: String): Boolean = getCategory(substanceName) != null

    fun getSubstanceDisplayName(substanceName: String): String =
        getSubstance(substanceName)?.displayName ?: substanceName

    private fun loadSubstanceFile(languageKey: String): SubstanceFile {
        val languageKeys = listOf(ROOT_LANGUAGE_KEY, FALLBACK_LANGUAGE_KEY, languageKey).distinct()
        val categories = languageKeys.fold(emptyList<Category>()) { merged, key ->
            mergeCategories(merged, loadCategoriesForLanguage(key))
        }
        var substancesByFile = languageKeys.fold(emptyMap<String, JSONObject>()) { merged, key ->
            val v0 = mergeSubstanceJsonMaps(merged, loadSubstanceJsonForLanguage(key))
            mergeSubstanceJsonMaps(v0, loadSubstanceJsonFromExtensions(key, appContext))
        }

        val existing = parseSubstancesFromJsonMap(substancesByFile, languageKey)
        val existingNames = existing.mapTo(hashSetOf()) { it.name.lowercase() }
        val additions = oyamaCatalog.optJSONObject("entries")
        val newSubstances = additions?.keys()?.asSequence()?.mapNotNull { name ->
            if (name.lowercase() in existingNames) return@mapNotNull null
            val entry = additions.getJSONObject(name)
            val localizedName = entry.optJSONObject("localizedNames")?.optString(languageKey)
                ?.takeIf(String::isNotBlank)
            substanceParser.parseSubstance(entry)?.copy(localizedName = localizedName)
                ?.let { profiles.attachTo(it, languageKey) }
        }?.toList().orEmpty()
        val substances = (existing + newSubstances).sortedBy { it.name }

        return SubstanceFile(categories = categories, substances = substances)
    }

    private fun loadCategoriesForLanguage(languageKey: String): List<Category> {
        val path = "$SUBSTANCES_DIR/$languageKey/$CATEGORIES_FILE_NAME"

        val mergedJson = run {
            val baseArray = try {
                val baseText = appContext.assets.open(path).bufferedReader().use { it.readText() }
                JSONArray(baseText)
            } catch (_: Exception) {
                JSONArray()
            }

            val extDir = java.io.File(appContext.filesDir, "ext_packs")
            if (extDir.exists() && extDir.isDirectory) {
                extDir.listFiles()?.forEach { packDir ->
                    val extFile = java.io.File(packDir, path)
                    if (extFile.isFile) {
                        try {
                            val extArray = JSONArray(extFile.readText())
                            for (i in 0 until extArray.length()) {
                                baseArray.put(extArray.get(i))
                            }
                        } catch (_: Exception) {
                        }
                    }
                }
            }
            baseArray.toString()
        }

        return runCatching {
            substanceParser.parseCategories(mergedJson)
        }.getOrElse { emptyList() }
    }

    private fun loadSubstanceJsonForLanguage(languageKey: String): Map<String, JSONObject> {
        val directory = "$SUBSTANCES_DIR/$languageKey"
        val files = runCatching {
            appContext.assets.list(directory)?.toList() ?: emptyList()
        }.getOrElse {
            emptyList()
        }
        return files.filter { it.endsWith(".json") && it != CATEGORIES_FILE_NAME }
            .sorted()
            .mapNotNull { fileName ->
                runCatching {
                    appContext.assets.open("$directory/$fileName").bufferedReader().use { reader ->
                        val key = fileName.removeSuffix(".json")
                        key to JSONObject(reader.readText())
                    }
                }.getOrNull()
            }
            .toMap()
    }

    private fun loadSubstanceJsonFromExtensions(
        languageKey: String,
        context: android.content.Context
    ): Map<String, JSONObject> {
        val extDir = java.io.File(context.filesDir, "ext_packs")
        if (!extDir.exists()) return emptyMap()

        val files = extDir.listFiles()
            ?.flatMap { packDir ->
                val subDir = java.io.File(packDir, "substances/$languageKey")
                if (subDir.exists()) {
                    subDir.listFiles()?.toList() ?: emptyList()
                } else {
                    emptyList()
                }
            }
            ?: emptyList()

        return files
            .filter { it.name.endsWith(".json") && it.name != CATEGORIES_FILE_NAME }
            .sortedBy { it.name }
            .mapNotNull { file ->
                runCatching {
                    val key = file.nameWithoutExtension
                    val json = org.json.JSONObject(file.readText())
                    key to json
                }.getOrNull()
            }
            .toMap()
    }

    private fun mergeCategories(
        fallback: List<Category>,
        localized: List<Category>
    ): List<Category> {
        val merged = linkedMapOf<String, Category>()
        fallback.forEach { merged[it.name] = it }
        localized.forEach { merged[it.name] = it }
        return merged.values.toList()
    }

    private fun mergeSubstanceJsonMaps(
        fallback: Map<String, JSONObject>,
        localized: Map<String, JSONObject>
    ): Map<String, JSONObject> {
        val merged = linkedMapOf<String, JSONObject>()
        fallback.forEach { (key, value) -> merged[key] = value }
        localized.forEach { (key, value) ->
            val existing = merged[key]
            merged[key] = if (existing == null) {
                value
            } else {
                mergeJsonObjects(existing, value)
            }
        }
        return merged
    }

    private fun deepCopyJson(obj: JSONObject): JSONObject {
        val copy = JSONObject()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val value = obj.get(key)
            copy.put(
                key,
                when (value) {
                    is JSONObject -> deepCopyJson(value)
                    is JSONArray -> deepCopyJson(value)
                    else -> value
                }
            )
        }
        return copy
    }

    private fun deepCopyJson(arr: JSONArray): JSONArray {
        val copy = JSONArray()
        for (i in 0 until arr.length()) {
            val value = arr.get(i)
            copy.put(
                when (value) {
                    is JSONObject -> deepCopyJson(value)
                    is JSONArray -> deepCopyJson(value)
                    else -> value
                }
            )
        }
        return copy
    }

    private fun mergeJsonObjects(base: JSONObject, overlay: JSONObject): JSONObject {
        val result = deepCopyJson(base)
        val keys = overlay.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val overlayValue = overlay.get(key)
            val baseValue = result.opt(key)
            val mergedValue = if (overlayValue is JSONObject && baseValue is JSONObject) {
                mergeJsonObjects(baseValue, overlayValue)
            } else if (overlayValue is JSONObject) {
                deepCopyJson(overlayValue)
            } else if (overlayValue is JSONArray) {
                deepCopyJson(overlayValue)
            } else {
                overlayValue
            }
            result.put(key, mergedValue)
        }
        return result
    }

    private fun parseSubstancesFromJsonMap(
        substancesByFile: Map<String, JSONObject>,
        languageKey: String
    ): List<Substance> = substancesByFile.toSortedMap().mapNotNull { (key, json) ->
        if (!json.has("name")) {
            json.put("name", key)
        }
        substanceParser.parseSubstance(json)
            ?.let(::attachOyamaTimings)
            ?.let { profiles.attachTo(it, languageKey) }
    }

    private fun attachOyamaTimings(substance: Substance): Substance {
        val supplement = oyamaCatalog.optJSONObject("supplements")?.optJSONObject(substance.name)
            ?: return substance
        if (supplement.optJSONArray("roas")?.length() == 0) {
            return substance.copy(supplementalCatalogUrl = supplement.optString("supplementalCatalogUrl"))
        }
        val parsed = substanceParser.parseSubstance(supplement) ?: return substance
        val routes = substance.roas.associateByTo(linkedMapOf()) { it.route }
        parsed.roas.forEach { published ->
            val current = routes[published.route]
            if (current == null) {
                routes[published.route] = published
            } else if (current.roaDuration == null && current.kinetics.isEmpty()) {
                routes[published.route] = current.copy(
                    roaDuration = published.roaDuration,
                    durationSource = published.durationSource
                )
            }
        }
        return substance.copy(roas = routes.values.toList(), supplementalCatalogUrl = parsed.supplementalCatalogUrl)
    }

    private fun readCatalogMetadata(fileName: String): JSONObject = runCatching {
        appContext.assets.open("$SUBSTANCES_DIR/$fileName").bufferedReader().use {
            JSONObject(it.readText())
        }
    }.getOrElse { JSONObject() }

    override fun getAllSubstances(): List<Substance> {
        ensureLanguageLoaded()
        return substanceFile.substances
    }

    override fun getAllSubstancesWithCategories(): List<SubstanceWithCategories> {
        ensureLanguageLoaded()
        return substanceFile.allSubstancesWithCategories
    }

    override fun getAllCategories(): List<Category> {
        ensureLanguageLoaded()
        return substanceFile.categories
    }

    fun getCatalogSize(): Int {
        ensureLanguageLoaded()
        return substanceFile.substancesMap.size
    }

    fun getCategoryCounts(): Map<String, Int> {
        ensureLanguageLoaded()
        return substanceFile.categoryCounts
    }

    override fun getSubstance(substanceName: String): Substance? {
        ensureLanguageLoaded()
        return substanceFile.substancesMap[substanceName]
    }

    override fun getCategory(categoryName: String): Category? {
        ensureLanguageLoaded()
        return substanceFile.categoriesMap[categoryName]
    }

    override fun getSubstanceWithCategories(substanceName: String): SubstanceWithCategories? {
        ensureLanguageLoaded()
        val substance = substanceFile.substancesMap[substanceName] ?: return null
        return SubstanceWithCategories(
            substance = substance.copy(supplementalReferences = getSupplementalReferences(substanceName)),
            categories = substance.categories.mapNotNull { substanceFile.categoriesMap[it] }
        )
    }

    private fun getSupplementalReferences(substanceName: String): List<SubstanceReferenceGroup> {
        val entry = oyamaCatalog.optJSONObject("entries")?.optJSONObject(substanceName)
            ?: oyamaCatalog.optJSONObject("supplements")?.optJSONObject(substanceName)
        val groups = entry?.optJSONArray("references") ?: return emptyList()
        return (0 until groups.length()).mapNotNull { index ->
            val group = groups.optJSONObject(index) ?: return@mapNotNull null
            val label = group.optString("label").takeIf(String::isNotBlank) ?: return@mapNotNull null
            val url = group.optString("url").takeIf { it.startsWith("https://") } ?: return@mapNotNull null
            val facts = group.optJSONObject("facts")
            SubstanceReferenceGroup(
                label = label,
                url = url,
                facts = facts?.keys()?.asSequence()?.sortedBy { key ->
                    when (key) {
                        "formula", "class" -> 0
                        "molar_mass", "half_life" -> 1
                        else -> 2
                    }
                }?.associateWith { facts.optString(it) }.orEmpty(),
            )
        }
    }
}

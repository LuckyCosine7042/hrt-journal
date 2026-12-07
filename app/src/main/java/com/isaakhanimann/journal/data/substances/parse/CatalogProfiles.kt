package com.isaakhanimann.journal.data.substances.parse

import com.isaakhanimann.journal.data.substances.classes.CommunityExperience
import com.isaakhanimann.journal.data.substances.classes.CatalogIdentity
import com.isaakhanimann.journal.data.substances.classes.Substance
import com.isaakhanimann.journal.data.substances.classes.SubstanceProfile
import java.net.URI
import org.json.JSONObject

internal class CatalogProfiles(
    private val clinical: JSONObject,
    private val wikiLinks: JSONObject,
    private val identities: JSONObject
) {
    fun attachTo(substance: Substance, languageKey: String): Substance {
        val language = languageKey.lowercase()
        val clinicalEntry = clinical.optJSONObject(substance.name)
        val wikiUrl = wikiLinks.optString(substance.name).takeIf(::isPsychonautWiki)
            ?: substance.url.takeIf(::isPsychonautWiki)
        val identity = identities.optJSONObject(substance.name)?.toIdentity(language)
        if (clinicalEntry == null && wikiUrl == null && identity == null) return substance
        return substance.copy(
            profile = clinicalEntry?.toProfile(language),
            psychonautWikiUrl = wikiUrl,
            catalogIdentity = identity
        )
    }

    private fun JSONObject.toIdentity(languageKey: String): CatalogIdentity? {
        val descriptions = optJSONObject("descriptions") ?: return null
        val description = descriptions.nonBlankString(languageKey)
            ?: descriptions.nonBlankString("en_us")
            ?: return null
        val source = nonBlankString("source") ?: return null
        return CatalogIdentity(description, source)
    }

    private fun JSONObject.toProfile(languageKey: String): SubstanceProfile? {
        val language = optJSONObject(languageKey) ?: optJSONObject("en_us") ?: return null
        val summary = language.nonBlankString("summary") ?: return null
        val felt = language.nonBlankString("felt") ?: return null
        val safety = language.nonBlankString("safety") ?: return null
        val source = nonBlankString("source") ?: return null
        return SubstanceProfile(summary, felt, safety, source, optJSONObject("community")?.let {
            val text = it.nonBlankString(languageKey) ?: it.nonBlankString("en_us")
            val url = it.nonBlankString("url")?.takeIf(::isPsychonautWiki)
            if (text != null && url != null) CommunityExperience(text, url) else null
        })
    }

    private fun JSONObject.nonBlankString(key: String): String? =
        optString(key, "").takeIf { !isNull(key) && it.isNotBlank() }

    private fun isPsychonautWiki(url: String): Boolean {
        val uri = runCatching { URI(url) }.getOrNull() ?: return false
        return uri.scheme == "https" && uri.host in wikiHosts && uri.path?.startsWith("/wiki/") == true
    }

    private companion object {
        val wikiHosts = setOf("psychonautwiki.org", "en.psychonautwiki.org", "m.psychonautwiki.org")
    }
}

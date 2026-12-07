package com.isaakhanimann.journal.data.substances.classes

data class SubstanceProfile(
    val summary: String,
    val felt: String,
    val safety: String,
    val source: String,
    val community: CommunityExperience?
)

data class CommunityExperience(val text: String, val source: String)

data class CatalogIdentity(val description: String, val source: String)

data class SubstanceReferenceGroup(
    val label: String,
    val url: String,
    val facts: Map<String, String>,
)

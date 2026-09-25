package com.shortcutalter.app.nlu

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Shape of `assets/iraqi_normalizer_master.json` — the intent/normalization catalog built in
 * `data/iraqi_normalizer/` (see `NORMALIZER_REPORT.md` there) and bundled into the app so
 * [IraqiIntentMatcher] can load it without a network call. Only the fields [IraqiIntentMatcher]
 * actually needs are declared; `kotlinx.serialization`'s `ignoreUnknownKeys` (see
 * [IraqiIntentMatcher.load]) skips everything else in that file (entity dictionaries,
 * generation policy, validation gates, execution policy) without needing to model it here too.
 */
@Serializable
data class IraqiNormalizerConfig(
    val normalization: NormalizationConfig,
    @SerialName("intent_catalog") val intentCatalog: List<IraqiIntent>,
)

@Serializable
data class NormalizationConfig(
    @SerialName("unicode_map") val unicodeMap: Map<String, String> = emptyMap(),
    val fillers: List<String> = emptyList(),
    @SerialName("token_rules") val tokenRules: List<IraqiTokenRule> = emptyList(),
)

@Serializable
data class IraqiTokenRule(
    val id: String = "",
    val pattern: String,
    val replacement: String,
    val priority: Int = 0,
)

@Serializable
data class IraqiIntent(
    val id: String,
    val category: String = "",
    @SerialName("name_ar") val nameAr: String = "",
    val canonical: String = "",
    val patterns: List<String> = emptyList(),
    val entities: IraqiIntentEntities = IraqiIntentEntities(),
    val priority: Int = 1,
    val safety: String = "none",
)

@Serializable
data class IraqiIntentEntities(
    val required: List<String> = emptyList(),
    val optional: List<String> = emptyList(),
)

package com.habital.app.data.campaigns

import android.content.Context
import com.habital.app.domain.model.CampaignBoss
import com.habital.app.domain.model.CampaignChapter
import com.habital.app.domain.model.CampaignDefinition
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.LocalDate

@Serializable
private data class CampaignPackDto(
    val campaignId: String,
    val title: String,
    val accentHex: String,
    val isPrologue: Boolean,
    val startDate: String,
    val endDate: String,
    val worldIntro: String = "",
    val whyWeJourney: String = "",
    val boss: CampaignBossDto,
    val chapters: List<CampaignChapterDto>,
)

@Serializable
private data class CampaignBossDto(
    val name: String,
    val archetype: String,
    val enemyProfile: String = "",
    val introLore: String,
    val defeatLore: String,
)

@Serializable
private data class CampaignChapterDto(
    val id: String,
    val order: Int,
    val title: String,
    val landmark: String,
    val hpThresholdRatio: Double,
    val loreText: String,
    val miniBossName: String? = null,
    val miniBossArchetype: String? = null,
)

class AssetCampaignRepository(
    private val context: Context,
) {
    private val json = Json { ignoreUnknownKeys = true }

    @Volatile
    private var cachedCampaigns: List<CampaignDefinition>? = null

    fun loadAllCampaigns(): List<CampaignDefinition> {
        cachedCampaigns?.let { return it }
        synchronized(this) {
            cachedCampaigns?.let { return it }
            val files = context.assets.list(CAMPAIGNS_DIR)
                ?.filter { it.endsWith(".json") }
                ?.sorted()
                .orEmpty()

            val loaded = files.mapNotNull { fileName ->
                runCatching {
                    val raw = context.assets.open("$CAMPAIGNS_DIR/$fileName")
                        .bufferedReader(Charsets.UTF_8)
                        .use { it.readText() }
                    parseCampaignJson(raw)
                }.getOrNull()
            }.sortedBy { it.startDate }

            cachedCampaigns = loaded
            return loaded
        }
    }

    fun getCampaignById(campaignId: String): CampaignDefinition? =
        loadAllCampaigns().firstOrNull { it.campaignId == campaignId }

    companion object {
        const val CAMPAIGNS_DIR = "campaigns"

        fun parseCampaignJson(raw: String): CampaignDefinition {
            val dto = Json { ignoreUnknownKeys = true }.decodeFromString<CampaignPackDto>(raw)
            return CampaignDefinition(
                campaignId = dto.campaignId,
                title = dto.title,
                accentHex = dto.accentHex,
                isPrologue = dto.isPrologue,
                startDate = LocalDate.parse(dto.startDate),
                endDate = LocalDate.parse(dto.endDate),
                boss = CampaignBoss(
                    name = dto.boss.name,
                    archetype = dto.boss.archetype,
                    introLore = dto.boss.introLore,
                    defeatLore = dto.boss.defeatLore,
                    enemyProfile = dto.boss.enemyProfile,
                ),
                chapters = dto.chapters
                    .sortedBy { it.order }
                    .map { ch ->
                        CampaignChapter(
                            id = ch.id,
                            order = ch.order,
                            title = ch.title,
                            landmark = ch.landmark,
                            hpThresholdRatio = ch.hpThresholdRatio,
                            loreText = ch.loreText,
                            miniBossName = ch.miniBossName,
                            miniBossArchetype = ch.miniBossArchetype,
                        )
                    },
                worldIntro = dto.worldIntro,
                whyWeJourney = dto.whyWeJourney,
            )
        }
    }
}

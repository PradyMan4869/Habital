package com.habital.app.domain.campaign

import com.habital.app.domain.model.CampaignDefinition
import java.time.LocalDate

object CampaignSelector {
    const val WINTER_PROLOGUE_2026: String = "winter_prologue_2026"
    const val FALLBACK_CAMPAIGN_ID: String = "expedition_2027"

    fun selectCampaignId(
        date: LocalDate,
        availableCampaignIds: Set<String> = emptySet()
    ): String {
        val candidate = if (date.monthValue == 12 && date.dayOfMonth >= 21) {
            WINTER_PROLOGUE_2026
        } else {
            "expedition_${date.year}"
        }
        return when {
            availableCampaignIds.isEmpty() -> candidate
            candidate in availableCampaignIds -> candidate
            FALLBACK_CAMPAIGN_ID in availableCampaignIds -> FALLBACK_CAMPAIGN_ID
            else -> availableCampaignIds.first()
        }
    }

    fun selectCampaign(
        date: LocalDate,
        campaigns: List<CampaignDefinition>
    ): CampaignDefinition? {
        if (campaigns.isEmpty()) return null
        val id = selectCampaignId(date, campaigns.mapTo(mutableSetOf()) { it.campaignId })
        return campaigns.firstOrNull { it.campaignId == id }
            ?: campaigns.firstOrNull { it.campaignId == FALLBACK_CAMPAIGN_ID }
            ?: campaigns.first()
    }
}

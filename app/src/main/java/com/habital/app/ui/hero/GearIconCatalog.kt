package com.habital.app.ui.hero

import androidx.annotation.DrawableRes
import com.habital.app.R

object GearIconCatalog {
    private val map: Map<String, Int> = mapOf(
        // Starter
        "gear_oak_staff" to R.drawable.gear_oak_staff,
        "oak_staff" to R.drawable.gear_oak_staff,
        "gear_traveler_tunic" to R.drawable.gear_traveler_tunic,
        "traveler_tunic" to R.drawable.gear_traveler_tunic,
        "gear_brass_lantern" to R.drawable.gear_brass_lantern,
        "brass_lantern" to R.drawable.gear_brass_lantern,
        // Knight
        "gear_iron_blade" to R.drawable.gear_iron_blade,
        "iron_blade" to R.drawable.gear_iron_blade,
        "gear_shielded_mail" to R.drawable.gear_shielded_mail,
        "shielded_mail" to R.drawable.gear_shielded_mail,
        "gear_crest_resolve" to R.drawable.gear_crest_resolve,
        "crest_resolve" to R.drawable.gear_crest_resolve,
        // Scholar
        "gear_quill_rod" to R.drawable.gear_quill_rod,
        "quill_rod" to R.drawable.gear_quill_rod,
        "gear_inkbound_robe" to R.drawable.gear_inkbound_robe,
        "inkbound_robe" to R.drawable.gear_inkbound_robe,
        "gear_lantern_tome" to R.drawable.gear_lantern_tome,
        "lantern_tome" to R.drawable.gear_lantern_tome,
        // Mage
        "gear_starlight_staff" to R.drawable.gear_starlight_staff,
        "starlight_staff" to R.drawable.gear_starlight_staff,
        "gear_astral_cloak" to R.drawable.gear_astral_cloak,
        "astral_cloak" to R.drawable.gear_astral_cloak,
        "gear_ember_prism" to R.drawable.gear_ember_prism,
        "ember_prism" to R.drawable.gear_ember_prism,
    )

    @DrawableRes
    fun drawableFor(spriteKey: String): Int = map[spriteKey] ?: R.drawable.habital_emblem
}

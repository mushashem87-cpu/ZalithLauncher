package com.movtery.zalithlauncher.cloud

import android.content.Context
import android.widget.ImageView
import com.bumptech.glide.Glide
import java.util.UUID

/**
 * Cloud Launcher intro identity and player-skin loader.
 * The caller supplies a real UUID when available; Steve is always the safe fallback.
 */
object CloudIntroHelper {
    const val BRAND = "CLOUD LAUNCHER"
    private const val MOJANG_PROFILE = "https://sessionserver.mojang.com/session/minecraft/profile/"

    fun loadPlayerSkin(
        context: Context,
        playerUuid: UUID?,
        target: ImageView,
        steveFallbackResId: Int
    ) {
        target.contentDescription = "$BRAND player skin"
        target.setImageResource(steveFallbackResId)
        if (playerUuid == null) return

        // The session profile endpoint is not a direct skin PNG endpoint.
        // Use the public Crafatar skin endpoint, and retain Steve on any failure.
        val skinUrl = "https://crafatar.com/skins/$playerUuid"
        Glide.with(target)
            .load(skinUrl)
            .placeholder(steveFallbackResId)
            .error(steveFallbackResId)
            .into(target)
    }

    fun introTitle(): String = BRAND
}

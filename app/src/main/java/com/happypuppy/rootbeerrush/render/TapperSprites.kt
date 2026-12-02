package com.happypuppy.rootbeerrush.render

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Texture
import com.happypuppy.rootbeerrush.sim.VenueTheme

/**
 * Loads and owns all 16-bit arcade textures in assets/sprites/.
 */
class TapperSprites {
    val bgSaloon: Texture? = load("sprites/bg_saloon.png")
    val bgDiner: Texture? = load("sprites/bg_diner.png")
    val bgPunk: Texture? = load("sprites/bg_punk.png")
    val bgCantina: Texture? = load("sprites/bg_cantina.png")

    val bartenderIdle: Texture? = load("sprites/bartender_idle.png")
    val bartenderPour: Texture? = load("sprites/bartender_pour.png")

    val patronSaloon: Texture? = load("sprites/patron_saloon.png")
    val patronDiner: Texture? = load("sprites/patron_diner.png")
    val patronPunk: Texture? = load("sprites/patron_punk.png")
    val patronCantina: Texture? = load("sprites/patron_cantina.png")

    val mugFull: Texture? = load("sprites/prop_mug_full.png")
    val mugEmpty: Texture? = load("sprites/prop_mug_empty.png")
    val kegTap: Texture? = load("sprites/prop_keg_tap.png")
    val saloonDoor: Texture? = load("sprites/prop_saloon_door.png")
    val tipCash: Texture? = load("sprites/prop_tip_cash.png")
    val sodaCan: Texture? = load("sprites/prop_soda_can.png")

    fun backdropFor(venue: VenueTheme): Texture? = when (venue) {
        VenueTheme.SALOON -> bgSaloon
        VenueTheme.SPORTS_DINER -> bgDiner
        VenueTheme.PUNK_CLUB -> bgPunk
        VenueTheme.SPACE_CANTINA -> bgCantina
    }

    fun patronFor(venue: VenueTheme): Texture? = when (venue) {
        VenueTheme.SALOON -> patronSaloon
        VenueTheme.SPORTS_DINER -> patronDiner
        VenueTheme.PUNK_CLUB -> patronPunk
        VenueTheme.SPACE_CANTINA -> patronCantina
    }

    private fun load(path: String): Texture? {
        val file = Gdx.files.internal(path)
        if (!file.exists()) return null
        return Texture(file).apply {
            setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
        }
    }

    fun dispose() {
        bgSaloon?.dispose()
        bgDiner?.dispose()
        bgPunk?.dispose()
        bgCantina?.dispose()
        bartenderIdle?.dispose()
        bartenderPour?.dispose()
        patronSaloon?.dispose()
        patronDiner?.dispose()
        patronPunk?.dispose()
        patronCantina?.dispose()
        mugFull?.dispose()
        mugEmpty?.dispose()
        kegTap?.dispose()
        saloonDoor?.dispose()
        tipCash?.dispose()
        sodaCan?.dispose()
    }
}

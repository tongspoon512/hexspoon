package dev.hexspoon.neoforge.client

import com.mojang.blaze3d.platform.InputConstants
import net.minecraft.client.KeyMapping
import net.minecraft.resources.Identifier

/**
 * HexSpoon 自己的键位。
 */
object HexSpoonNeoForgeKeybinds {
    val CATEGORY: KeyMapping.Category =
        KeyMapping.Category.register(Identifier.fromNamespaceAndPath("hexspoon", "binds"))

    val openCassettes: KeyMapping = KeyMapping(
        "key.hexcassettes.ponder_cassette",
        InputConstants.KEY_G,
        CATEGORY
    )

    val openSpellWheel: KeyMapping = KeyMapping(
        "key.spellwheel.open",
        InputConstants.KEY_GRAVE,
        CATEGORY
    )
}

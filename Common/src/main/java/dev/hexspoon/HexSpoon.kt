package dev.hexspoon

import net.minecraft.resources.Identifier

object HexSpoon {
    const val MOD_ID = "hexspoon"

    @JvmStatic
    fun id(path: String): Identifier = Identifier.fromNamespaceAndPath(MOD_ID, path)
}

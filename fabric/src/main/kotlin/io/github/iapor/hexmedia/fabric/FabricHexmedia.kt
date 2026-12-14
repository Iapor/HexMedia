package io.github.iapor.hexmedia.fabric

import io.github.iapor.hexmedia.Hexmedia
import net.fabricmc.api.ModInitializer

object FabricHexmedia : ModInitializer {
    override fun onInitialize() {
        Hexmedia.init()
    }
}

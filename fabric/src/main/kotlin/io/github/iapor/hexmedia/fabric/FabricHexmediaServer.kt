package io.github.iapor.hexmedia.fabric

import io.github.iapor.hexmedia.Hexmedia
import net.fabricmc.api.DedicatedServerModInitializer

object FabricHexmediaServer : DedicatedServerModInitializer {
    override fun onInitializeServer() {
        Hexmedia.initServer()
    }
}

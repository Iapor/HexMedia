package io.github.iapor.hexmedia.fabric

import io.github.iapor.hexmedia.HexmediaClient
import net.fabricmc.api.ClientModInitializer

object FabricHexmediaClient : ClientModInitializer {
    override fun onInitializeClient() {
        HexmediaClient.init()
    }
}

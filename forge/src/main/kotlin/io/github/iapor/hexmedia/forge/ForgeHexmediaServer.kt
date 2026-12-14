package io.github.iapor.hexmedia.forge

import io.github.iapor.hexmedia.Hexmedia
import net.minecraftforge.fml.event.lifecycle.FMLDedicatedServerSetupEvent

object ForgeHexmediaServer {
    @Suppress("UNUSED_PARAMETER")
    fun init(event: FMLDedicatedServerSetupEvent) {
        Hexmedia.initServer()
    }
}

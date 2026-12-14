package io.github.iapor.hexmedia.fabric

import com.terraformersmc.modmenu.api.ConfigScreenFactory
import com.terraformersmc.modmenu.api.ModMenuApi
import io.github.iapor.hexmedia.HexmediaClient

object FabricHexmediaModMenu : ModMenuApi {
    override fun getModConfigScreenFactory() = ConfigScreenFactory(HexmediaClient::getConfigScreen)
}

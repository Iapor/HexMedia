package io.github.iapor.hexmedia.forge

import dev.architectury.platform.forge.EventBuses
import io.github.iapor.hexmedia.Hexmedia
import io.github.iapor.hexmedia.forge.datagen.ForgeHexmediaDatagen
import net.minecraftforge.common.MinecraftForge
import net.minecraftforge.fml.common.Mod
import thedarkcolour.kotlinforforge.forge.MOD_BUS

@Mod(Hexmedia.MODID)
class ForgeHexmedia {
    init {
        MOD_BUS.apply {
            EventBuses.registerModEventBus(Hexmedia.MODID, this)
            addListener(ForgeHexmediaClient::init)
            addListener(ForgeHexmediaDatagen::init)
            addListener(ForgeHexmediaServer::init)
        }
        // 游戏总线事件：牛奶不能解除钻心剜骨
        MinecraftForge.EVENT_BUS.addListener(ForgeHexmediaEvents::onEffectRemove)
        Hexmedia.init()
    }
}

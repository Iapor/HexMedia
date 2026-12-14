package io.github.iapor.hexmedia

import dev.architectury.event.events.client.ClientPlayerEvent
import io.github.iapor.hexmedia.config.HexmediaClientConfig
import io.github.iapor.hexmedia.networking.ClientEnlightenedPlayers
import me.shedaniel.autoconfig.AutoConfig
import net.minecraft.client.gui.screens.Screen

object HexmediaClient {
    fun init() {
        HexmediaClientConfig.init()
        // 退出世界时清掉“已启蒙玩家”缓存
        ClientPlayerEvent.CLIENT_PLAYER_QUIT.register { ClientEnlightenedPlayers.clear() }
    }

    fun getConfigScreen(parent: Screen): Screen {
        return AutoConfig.getConfigScreen(HexmediaClientConfig.GlobalConfig::class.java, parent).get()
    }
}

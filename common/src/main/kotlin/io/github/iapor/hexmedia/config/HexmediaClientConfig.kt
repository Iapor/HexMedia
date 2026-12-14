package io.github.iapor.hexmedia.config

import dev.architectury.event.events.client.ClientPlayerEvent
import me.shedaniel.autoconfig.AutoConfig
import me.shedaniel.autoconfig.ConfigHolder
import me.shedaniel.autoconfig.annotation.Config
import me.shedaniel.autoconfig.annotation.ConfigEntry.Category
import me.shedaniel.autoconfig.annotation.ConfigEntry.Gui.TransitiveObject
import me.shedaniel.autoconfig.serializer.PartitioningSerializer
import me.shedaniel.autoconfig.serializer.PartitioningSerializer.GlobalData
import me.shedaniel.autoconfig.serializer.Toml4jConfigSerializer
import net.minecraft.world.InteractionResult
import io.github.iapor.hexmedia.Hexmedia

object HexmediaClientConfig {
    @JvmStatic
    lateinit var holder: ConfigHolder<GlobalConfig>

    fun init() {
        holder = AutoConfig.register(
            GlobalConfig::class.java,
            PartitioningSerializer.wrap(::Toml4jConfigSerializer),
        )

        // when we change the server config in the client gui, also send it to the server config class
        holder.registerSaveListener { _, config ->
            HexmediaServerConfig.holder.config = HexmediaServerConfig.GlobalConfig(config.server)
            InteractionResult.PASS
        }

        // when we leave a server, clear our local copy of its config
        ClientPlayerEvent.CLIENT_PLAYER_QUIT.register { _ ->
            HexmediaServerConfig.onSyncConfig(null)
        }
    }

    @Config(name = Hexmedia.MODID)
    class GlobalConfig : GlobalData() {
        // 客户端没有自己的可配置项；这里只放服务器配置的本地副本。
        @Category("server")
        @TransitiveObject
        val server = HexmediaServerConfig.ServerConfig()
    }
}

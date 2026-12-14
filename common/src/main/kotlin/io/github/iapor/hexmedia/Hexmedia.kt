package io.github.iapor.hexmedia

import net.minecraft.resources.ResourceLocation
import org.apache.logging.log4j.LogManager
import org.apache.logging.log4j.Logger
import dev.architectury.event.events.common.PlayerEvent
import dev.architectury.event.events.common.TickEvent
import io.github.iapor.hexmedia.block.MediaBarrierRules
import io.github.iapor.hexmedia.command.HexmediaCommands
import io.github.iapor.hexmedia.config.HexmediaServerConfig
import io.github.iapor.hexmedia.item.WreathRules
import io.github.iapor.hexmedia.networking.HexmediaNetworking
import io.github.iapor.hexmedia.registry.HexmediaActions
import io.github.iapor.hexmedia.registry.HexmediaBlocks
import io.github.iapor.hexmedia.registry.HexmediaEffects
import io.github.iapor.hexmedia.registry.HexmediaItems

object Hexmedia {
    const val MODID = "hexmedia"

    @JvmField
    val LOGGER: Logger = LogManager.getLogger(MODID)

    @JvmStatic
    fun id(path: String) = ResourceLocation(MODID, path)

    fun init() {
        HexmediaServerConfig.init()
        initRegistries(
            HexmediaActions,
            HexmediaEffects,
            HexmediaBlocks,
            HexmediaItems,
        )
        HexmediaNetworking.init()
        HexmediaCommands.init()

        // 把“已获得 hexcasting:enlightenment”同步给客户端，供媒质屏障的碰撞判断使用
        PlayerEvent.PLAYER_JOIN.register { player -> MediaBarrierRules.sync(player) }
        PlayerEvent.PLAYER_ADVANCEMENT.register { player, advancement ->
            MediaBarrierRules.onAdvancement(player, advancement)
        }

        // 每 tick 维护「荆棘之冠」的媒质消耗减免（每个正面/中性效果 -5%，最多 -50%）
        TickEvent.PLAYER_POST.register { player ->
            WreathRules.updateMediaConsumption(player)
        }
    }

    fun initServer() {
        HexmediaServerConfig.initServer()
    }
}

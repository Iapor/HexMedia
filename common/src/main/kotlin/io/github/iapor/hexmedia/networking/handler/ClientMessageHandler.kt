package io.github.iapor.hexmedia.networking.handler

import dev.architectury.networking.NetworkManager.PacketContext
import io.github.iapor.hexmedia.config.HexmediaServerConfig
import io.github.iapor.hexmedia.networking.ClientEnlightenedPlayers
import io.github.iapor.hexmedia.networking.msg.*

fun HexmediaMessageS2C.applyOnClient(ctx: PacketContext) = ctx.queue {
    when (this) {
        is MsgSyncConfigS2C -> {
            HexmediaServerConfig.onSyncConfig(serverConfig)
        }

        is MsgEnlightenedS2C -> {
            ClientEnlightenedPlayers.mark(uuid)
        }

        // add more client-side message handlers here
    }
}

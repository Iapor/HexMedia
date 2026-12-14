package io.github.iapor.hexmedia.networking.msg

import dev.architectury.networking.NetworkChannel
import dev.architectury.networking.NetworkManager.PacketContext
import io.github.iapor.hexmedia.Hexmedia
import io.github.iapor.hexmedia.networking.HexmediaNetworking
import io.github.iapor.hexmedia.networking.handler.applyOnClient
import io.github.iapor.hexmedia.networking.handler.applyOnServer
import net.fabricmc.api.EnvType
import net.minecraft.network.FriendlyByteBuf
import net.minecraft.server.level.ServerPlayer
import java.util.function.Supplier

sealed interface HexmediaMessage

sealed interface HexmediaMessageC2S : HexmediaMessage {
    fun sendToServer() {
        HexmediaNetworking.CHANNEL.sendToServer(this)
    }
}

sealed interface HexmediaMessageS2C : HexmediaMessage {
    fun sendToPlayer(player: ServerPlayer) {
        HexmediaNetworking.CHANNEL.sendToPlayer(player, this)
    }

    fun sendToPlayers(players: Iterable<ServerPlayer>) {
        HexmediaNetworking.CHANNEL.sendToPlayers(players, this)
    }
}

sealed interface HexmediaMessageCompanion<T : HexmediaMessage> {
    val type: Class<T>

    fun decode(buf: FriendlyByteBuf): T

    fun T.encode(buf: FriendlyByteBuf)

    fun apply(msg: T, supplier: Supplier<PacketContext>) {
        val ctx = supplier.get()
        when (ctx.env) {
            EnvType.SERVER, null -> {
                Hexmedia.LOGGER.debug("Server received packet from {}: {}", ctx.player.name.string, this)
                when (msg) {
                    is HexmediaMessageC2S -> msg.applyOnServer(ctx)
                    else -> Hexmedia.LOGGER.warn("Message not handled on server: {}", msg::class)
                }
            }
            EnvType.CLIENT -> {
                Hexmedia.LOGGER.debug("Client received packet: {}", this)
                when (msg) {
                    is HexmediaMessageS2C -> msg.applyOnClient(ctx)
                    else -> Hexmedia.LOGGER.warn("Message not handled on client: {}", msg::class)
                }
            }
        }
    }

    fun register(channel: NetworkChannel) {
        channel.register(type, { msg, buf -> msg.encode(buf) }, ::decode, ::apply)
    }
}

package io.github.iapor.hexmedia.networking

import dev.architectury.networking.NetworkChannel
import io.github.iapor.hexmedia.Hexmedia
import io.github.iapor.hexmedia.networking.msg.HexmediaMessageCompanion

object HexmediaNetworking {
    val CHANNEL: NetworkChannel = NetworkChannel.create(Hexmedia.id("networking_channel"))

    fun init() {
        for (subclass in HexmediaMessageCompanion::class.sealedSubclasses) {
            subclass.objectInstance?.register(CHANNEL)
        }
    }
}

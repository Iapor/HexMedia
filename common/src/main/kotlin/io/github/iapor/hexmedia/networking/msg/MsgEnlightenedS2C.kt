package io.github.iapor.hexmedia.networking.msg

import net.minecraft.network.FriendlyByteBuf
import java.util.UUID

/** 服务端 → 客户端：告诉客户端这个 UUID 的玩家已经获得 hexcasting:enlightenment。 */
data class MsgEnlightenedS2C(val uuid: UUID) : HexmediaMessageS2C {
    companion object : HexmediaMessageCompanion<MsgEnlightenedS2C> {
        override val type = MsgEnlightenedS2C::class.java

        override fun decode(buf: FriendlyByteBuf) = MsgEnlightenedS2C(buf.readUUID())

        override fun MsgEnlightenedS2C.encode(buf: FriendlyByteBuf) {
            buf.writeUUID(uuid)
        }
    }
}

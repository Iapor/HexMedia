package io.github.iapor.hexmedia.networking

import java.util.Collections
import java.util.UUID

/**
 * 客户端缓存的“已启蒙玩家”UUID 集合。
 * 服务端在玩家登录/获得 hexcasting:enlightenment 时会发 [io.github.iapor.hexmedia.networking.msg.MsgEnlightenedS2C]。
 */
object ClientEnlightenedPlayers {
    private val ids: MutableSet<UUID> = Collections.synchronizedSet(mutableSetOf())

    fun mark(uuid: UUID) {
        ids.add(uuid)
    }

    fun contains(uuid: UUID): Boolean = ids.contains(uuid)

    /** 退出世界时清空，避免换存档后残留上一局的“已启蒙”记录。 */
    fun clear() {
        ids.clear()
    }
}

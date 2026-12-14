package io.github.iapor.hexmedia.block

import at.petrak.hexcasting.xplat.IXplatAbstractions
import io.github.iapor.hexmedia.networking.ClientEnlightenedPlayers
import io.github.iapor.hexmedia.networking.msg.MsgEnlightenedS2C
import net.minecraft.advancements.Advancement
import net.minecraft.core.BlockPos
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.Mob
import net.minecraft.world.entity.player.Player
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.state.BlockBehaviour
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.shapes.CollisionContext
import net.minecraft.world.phys.shapes.EntityCollisionContext
import net.minecraft.world.phys.shapes.Shapes
import net.minecraft.world.phys.shapes.VoxelShape

/**
 * 媒质屏障：对普通实体来说是一个完整方块，但被剥离意识的生物、以及拥有
 * hexcasting:enlightenment 进度的玩家可以自由穿过。
 *
 * 注意碰撞形状只在“有实体上下文的碰撞检测”里放行；hexcasting 的射线法术用的是
 * ClipContext.Block.COLLIDER + 空上下文，所以视线永远会被这个方块挡住。
 */
class MediaBarrierBlock(properties: BlockBehaviour.Properties) : Block(properties) {
    override fun getCollisionShape(
        state: BlockState,
        level: BlockGetter,
        pos: BlockPos,
        context: CollisionContext,
    ): VoxelShape {
        val entity = (context as? EntityCollisionContext)?.entity
        if (entity != null && MediaBarrierRules.canPass(entity)) return Shapes.empty()
        return Shapes.block()
    }
}

/** 媒质屏障的通过规则，以及“已启蒙”状态在客户端/服务端之间的同步。 */
object MediaBarrierRules {
    val ENLIGHTENMENT: ResourceLocation = ResourceLocation("hexcasting", "enlightenment")

    /** 这个实体能不能穿过屏障。 */
    fun canPass(entity: Entity): Boolean = when {
        entity is Player -> isEnlightened(entity)
        entity is Mob -> IXplatAbstractions.INSTANCE.isBrainswept(entity)
        else -> false
    }

    fun isEnlightened(player: Player): Boolean {
        if (player is ServerPlayer) {
            // 服务端：直接查玩家自己的进度。
            val advancement = player.server?.advancements?.getAdvancement(ENLIGHTENMENT) ?: return false
            return player.advancements.getOrStartProgress(advancement).isDone
        }
        // 客户端：进度数据不在实体上，用服务端同步过来的 UUID 集合。
        return ClientEnlightenedPlayers.contains(player.uuid)
    }

    /** 玩家登录/获得进度时，把“已启蒙”状态同步给客户端。 */
    fun sync(player: ServerPlayer) {
        val advancement = player.server?.advancements?.getAdvancement(ENLIGHTENMENT) ?: return
        if (player.advancements.getOrStartProgress(advancement).isDone) {
            MsgEnlightenedS2C(player.uuid).sendToPlayer(player)
        }
    }

    fun onAdvancement(player: ServerPlayer, advancement: Advancement) {
        if (advancement.id == ENLIGHTENMENT) {
            sync(player)
        }
    }
}

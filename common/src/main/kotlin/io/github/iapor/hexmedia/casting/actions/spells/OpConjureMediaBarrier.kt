package io.github.iapor.hexmedia.casting.actions.spells

import at.petrak.hexcasting.api.casting.ParticleSpray
import at.petrak.hexcasting.api.casting.RenderedSpell
import at.petrak.hexcasting.api.casting.castables.SpellAction
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.getVec3
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.mishaps.MishapBadBlock
import at.petrak.hexcasting.api.misc.MediaConstants
import io.github.iapor.hexmedia.registry.HexmediaBlocks
import net.minecraft.core.BlockPos
import net.minecraft.world.phys.Vec3

/**
 * 构筑媒质屏障（conjure_media_barrier），普通法术。
 *
 * 栈参数：vec -> 无
 * 在 vec 所在的方块位置放置一块媒质屏障。
 * 消耗：1 份紫水晶粉。
 */
object OpConjureMediaBarrier : SpellAction {
    override val argc = 1

    override fun execute(args: List<Iota>, env: CastingEnvironment): SpellAction.Result {
        val pos = BlockPos.containing(args.getVec3(0, argc))
        env.assertPosInRangeForEditing(pos)

        if (!env.world.getBlockState(pos).canBeReplaced()) {
            throw MishapBadBlock.of(pos, "replaceable")
        }

        return SpellAction.Result(
            Spell(pos),
            MediaConstants.DUST_UNIT,
            listOf(ParticleSpray.cloud(Vec3.atCenterOf(pos), 1.0)),
        )
    }

    private class Spell(val pos: BlockPos) : RenderedSpell {
        override fun cast(env: CastingEnvironment) {
            env.world.setBlockAndUpdate(pos, HexmediaBlocks.MEDIA_BARRIER.value.defaultBlockState())
        }
    }
}

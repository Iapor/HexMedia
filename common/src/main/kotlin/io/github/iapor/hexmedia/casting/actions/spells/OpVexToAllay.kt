package io.github.iapor.hexmedia.casting.actions.spells

import at.petrak.hexcasting.api.casting.ParticleSpray
import at.petrak.hexcasting.api.casting.RenderedSpell
import at.petrak.hexcasting.api.casting.castables.SpellAction
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.getEntity
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.mishaps.MishapBadEntity
import at.petrak.hexcasting.api.misc.MediaConstants
import at.petrak.hexcasting.api.utils.asTranslatedComponent
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.monster.Vex

/**
 * 整理思绪（vex_to_allay）。
 *
 * 栈参数：entity -> （一个恼鬼）
 * 效果：直接把恼鬼「移除」（不播放死亡动画/音效、也不掉落），
 * 并在它原本的位置生成一只悦灵。
 * 消耗：500000 点媒质，也就是 50 份紫水晶粉（[MediaConstants.DUST_UNIT] * 50）。
 */
object OpVexToAllay : SpellAction {
    /** 只需要一个参数：要转化的恼鬼。 */
    override val argc = 1

    override fun execute(args: List<Iota>, env: CastingEnvironment): SpellAction.Result {
        // 先取出实体参数，再自己判断类型，这样非恼鬼的实体也能给出明确的事故提示。
        val target = args.getEntity(0, argc)

        // 恼鬼必须在施法范围内。
        env.assertEntityInRange(target)

        // 只接受恼鬼；别的生物/玩家会抛出事故，并且不会消耗媒质。
        if (target !is Vex) {
            throw MishapBadEntity(target, "hexmedia.mishap.vex".asTranslatedComponent())
        }

        return SpellAction.Result(
            // 真正的移除和生成留到法术结算时（[Spell.cast]）执行。
            Spell(target),
            // 500000 点媒质 = 50 份紫水晶粉。
            MediaConstants.DUST_UNIT * 50,
            // 在恼鬼身体中间放一团法术粒子。
            listOf(ParticleSpray.cloud(target.position().add(0.0, target.bbHeight / 2.0, 0.0), 1.0)),
        )
    }

    /**
     * 真正的转化效果。
     *
     * 注意：cast 里不要抛 mishap；所有会失败的检查都应该在 execute 里完成。
     */
    private data class Spell(val target: Vex) : RenderedSpell {
        override fun cast(env: CastingEnvironment) {
            // 如果恼鬼在结算之前已经被移除，就什么都不做。
            if (target.isRemoved) return

            val level = env.world
            // 先记下它原本的位置，再移除。
            val pos = target.position()

            // 直接 discard()，也就是用 DISCARDED 原因移除实体：
            // 不会调用 hurt/die，所以没有死亡动画、死亡音效、掉落物和经验。
            target.discard()

            // 在原本的位置生成一只悦灵。
            val allay = EntityType.ALLAY.create(level) ?: return
            allay.moveTo(pos.x, pos.y, pos.z)
            level.addFreshEntity(allay)
        }
    }
}

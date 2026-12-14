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
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.animal.allay.Allay
import net.minecraft.world.phys.Vec3

/**
 * 发散思维（allay_to_vex）。
 *
 * 栈参数：entity -> （一个悦灵）
 * 效果：直接把悦灵「移除」（不播放死亡动画/音效、也不掉落），
 * 并在它原本的位置生成两个恼鬼，两个恼鬼各获得 60 秒的：
 * 力量 III、发光 I、抗性提升 I、生命提升 X、生命恢复 IV。
 * 消耗：500000 点媒质，也就是 50 份紫水晶粉（[MediaConstants.DUST_UNIT] * 50）。
 */
object OpAllayToVex : SpellAction {
    /** 只需要一个参数：要转化的悦灵。 */
    override val argc = 1

    /** 所有效果的持续时间：60 秒 = 1200 tick。 */
    private const val EFFECT_DURATION = 1200

    override fun execute(args: List<Iota>, env: CastingEnvironment): SpellAction.Result {
        // 取实体参数（任何实体都会先取出来，再自己判断类型，这样能给玩家更明确的事故提示）。
        val target = args.getEntity(0, argc)

        // 悦灵必须在施法范围内。
        env.assertEntityInRange(target)

        // 只接受悦灵；别的生物/玩家会抛出事故，并且不会消耗媒质。
        if (target !is Allay) {
            throw MishapBadEntity(target, "hexmedia.mishap.allay".asTranslatedComponent())
        }

        return SpellAction.Result(
            // 真正的移除和生成留到法术结算时（[Spell.cast]）执行。
            Spell(target),
            // 500000 点媒质 = 50 份紫水晶粉。
            MediaConstants.DUST_UNIT * 50,
            // 在悦灵身体中间放一团法术粒子。
            listOf(ParticleSpray.cloud(target.position().add(0.0, target.bbHeight / 2.0, 0.0), 1.0)),
        )
    }

    /**
     * 真正的转化效果。
     *
     * 注意：cast 里不要抛 mishap；所有会失败的检查都应该在 execute 里完成。
     */
    private data class Spell(val target: Allay) : RenderedSpell {
        override fun cast(env: CastingEnvironment) {
            // 如果悦灵在结算之前已经被移除（被别的法术/玩家弄走了），就什么都不做。
            if (target.isRemoved) return

            val level = env.world
            // 先记下它原本的位置，再移除。
            val pos = target.position()

            // 直接 discard()，也就是用 DISCARDED 原因移除实体：
            // 不会调用 hurt/die，所以没有死亡动画、死亡音效、掉落物和经验。
            target.discard()

            // 在原本的位置生成两个恼鬼。
            repeat(2) {
                val vex = EntityType.VEX.create(level) ?: return
                vex.moveTo(pos.x, pos.y, pos.z)

                // 力量 III（amplifier 2）、发光 I（amplifier 0）、抗性提升 I（amplifier 0），各 60 秒。
                // 注意药水等级 = amplifier + 1。
                vex.addEffect(MobEffectInstance(MobEffects.DAMAGE_BOOST, EFFECT_DURATION, 2))
                vex.addEffect(MobEffectInstance(MobEffects.GLOWING, EFFECT_DURATION, 0))
                vex.addEffect(MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, EFFECT_DURATION, 0))

                // 生命提升 X（amplifier 9）：每级 +4 点生命上限，10 级就是 +40 点，持续 60 秒。
                vex.addEffect(MobEffectInstance(MobEffects.HEALTH_BOOST, EFFECT_DURATION, 9))
                // 生命恢复 IV（amplifier 3）：持续 60 秒。
                vex.addEffect(MobEffectInstance(MobEffects.REGENERATION, EFFECT_DURATION, 3))

                level.addFreshEntity(vex)
            }
        }
    }
}

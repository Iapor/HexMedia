package io.github.iapor.hexmedia.casting.actions.spells

import at.petrak.hexcasting.api.casting.ParticleSpray
import at.petrak.hexcasting.api.casting.RenderedSpell
import at.petrak.hexcasting.api.casting.castables.SpellAction
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.getLivingEntityButNotArmorStand
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.misc.MediaConstants
import io.github.iapor.hexmedia.item.WreathOfTormentItem
import io.github.iapor.hexmedia.mob_effect.CrucioCursedEffect
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.player.Player
import kotlin.math.ceil

/**
 * 钻心剜骨（crucio），卓越法术。
 *
 * 栈参数：entity -> 无
 * 效果：给目标挂上 60 秒的 [CrucioCursedEffect]。
 * 消耗：目标当前生命值 × 5 份紫水晶粉，向上取整；目标是非自己的玩家时翻倍；目标是自己时固定 5 份。
 *
 * 媒质通过 [SpellAction.Result.cost] 交给咒法学扣除：扣不出来（包括过度施法把施法者抽死之后
 * 仍然不够）时，引擎会抛出事故，[Spell.cast] 根本不会执行，所以效果不会被挂上。
 */
object OpCrucio : SpellAction {
    /** 只需要一个参数：目标生物。 */
    override val argc = 1

    /** 效果持续 60 秒。 */
    private const val DURATION = 1200

    override fun execute(args: List<Iota>, env: CastingEnvironment): SpellAction.Result {
        // 目标必须是生物（玩家也算），盔甲架之类的不行。
        val target = args.getLivingEntityButNotArmorStand(0, argc)
        env.assertEntityInRange(target)

        // 戴着苦痛花环时固定 5 粉；否则 ceil(当前生命 × 5)，其他玩家翻倍，自己固定 5 份。
        val caster = env.castingEntity
        val cost = if (caster is Player && WreathOfTormentItem.isWearing(caster)) {
            5L * MediaConstants.DUST_UNIT
        } else {
            val baseDust = ceil(target.health.toDouble() * 5.0).toLong()
            val dust = when {
                target === env.castingEntity -> 5L
                target is Player -> baseDust * 2L
                else -> baseDust
            }
            dust * MediaConstants.DUST_UNIT
        }

        return SpellAction.Result(
            Spell(target),
            cost,
            listOf(ParticleSpray.cloud(target.position().add(0.0, target.bbHeight / 2.0, 0.0), 1.0)),
        )
    }

    /** 真正的效果：挂上诅咒。 */
    private data class Spell(val target: LivingEntity) : RenderedSpell {
        override fun cast(env: CastingEnvironment) {
            if (!target.isAlive) return
            // 用 forceAddEffect 而不是 addEffect：末影龙、凋零这类 Boss 重写了 addEffect
            // 并直接返回 false（它们拒绝一切药水效果），只有 forceAddEffect 能绕过。
            target.forceAddEffect(MobEffectInstance(CrucioCursedEffect, DURATION, 0), null)
        }
    }
}

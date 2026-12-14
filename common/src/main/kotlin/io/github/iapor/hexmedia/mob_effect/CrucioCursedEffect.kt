package io.github.iapor.hexmedia.mob_effect

import at.petrak.hexcasting.api.casting.mishaps.Mishap
import io.github.iapor.hexmedia.config.HexmediaServerConfig
import io.github.iapor.hexmedia.item.WreathOfTormentItem
import io.github.iapor.hexmedia.registry.HexmediaDamageTypes
import net.minecraft.core.registries.Registries
import net.minecraft.server.level.ServerPlayer
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.world.damagesource.DamageSource
import net.minecraft.world.effect.MobEffect
import net.minecraft.world.effect.MobEffectCategory
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.Mob
import net.minecraft.world.entity.ai.attributes.AttributeMap
import net.minecraft.world.entity.ai.attributes.AttributeModifier
import net.minecraft.world.entity.ai.attributes.Attributes
import java.util.WeakHashMap
import kotlin.math.cos
import kotlin.math.sin

/**
 * 钻心剜骨（crucio_cursed）。
 *
 * 这是一个负面、不能被牛奶解除、持续 60 秒的诅咒（时长由施法者传入的 MobEffectInstance 决定）：
 * 1. 进行性加重的真实伤害：每 20 tick 1 点，在 100 tick 内线性加快到每 tick 1 点；最多打到 1 点生命，
 *    同时把生命值锁在“上一刻”的值，阻止任何形式的回复。
 * 2. 对非玩家生物：清除攻击目标，并让它们每秒（±0.5 秒）随机换一个方向乱走。
 * 3. 持续播放目标自己的受伤音效（可以在服务器配置里关掉）。
 * 4. 生命 ≤1 时：播一次悦灵死亡音效；怪物移动速度 -90%，但仍持续随机转向，
 *    表现成走不动、在原地挣扎（不影响被推动/传送/驱动法术）；玩家改为缓慢 II，
 *    生存模式正在飞的玩家会被剥夺飞行。
 *
 * 状态用 WeakHashMap 按实体实例保存，在 addAttributeModifiers / removeAttributeModifiers 里建立和清理。
 */
object CrucioCursedEffect : MobEffect(MobEffectCategory.HARMFUL, 0x6A0DAD) {
    /** 初始伤害间隔：20 tick 一次。 */
    private const val START_INTERVAL = 20.0

    /** 用 100 tick（5 秒）线性加速到 1 tick 一次。 */
    private const val RAMP_TICKS = 100.0

    /** 惨叫每 24 tick（1.2 秒）播放一次；音效本身约 0.81 秒，这样不会重叠。 */
    private const val CRY_INTERVAL = 24L

    /** 每个被诅咒实体的运行时状态。 */
    private class State(val startTime: Long, var lastHealth: Float) {
        var nextDamage = startTime
        var nextWander = startTime
        var nextCry = startTime
        var lockedDown = false
        var speedModifier: AttributeModifier? = null
        var mayflyBefore: Boolean? = null
        var wasFlying = false
        var hadSlownessBefore = false
    }

    private val states = WeakHashMap<LivingEntity, State>()

    /** 每个 tick 都要跑，所以恒为 true。 */
    override fun isDurationEffectTick(duration: Int, amplifier: Int): Boolean = true

    override fun addAttributeModifiers(entity: LivingEntity, attributes: AttributeMap, amplifier: Int) {
        if (entity.level().isClientSide) return
        states.getOrPut(entity) { State(entity.level().gameTime, entity.health) }
    }

    override fun removeAttributeModifiers(entity: LivingEntity, attributes: AttributeMap, amplifier: Int) {
        val state = states.remove(entity) ?: return
        restore(entity, state)
    }

    override fun applyEffectTick(entity: LivingEntity, amplifier: Int) {
        if (entity.level().isClientSide) return

        // 戴着受难者的苦痛花环时，钻心剜骨不再造成伤害、音效、减速、阻止回血；
        // 相反会通过 MixinPlayerBasedCastEnv 获得 +32 格施法范围。
        if (WreathOfTormentItem.isWearing(entity)) return

        val level = entity.level()
        val now = level.gameTime
        val state = states.getOrPut(entity) { State(now, entity.health) }

        // 1. 生命值只许降不许升：上一刻是多少，现在就最多是多少。
        val health = entity.health
        if (health > state.lastHealth) {
            entity.health = state.lastHealth
        } else {
            state.lastHealth = health
        }

        // 2. 进行性加重的真实伤害，打到 1 点为止。
        if (now >= state.nextDamage) {
            val current = entity.health
            if (current > 1.0f) {
                val elapsed = (now - state.startTime).coerceAtLeast(0L)
                val progress = (elapsed.toDouble() / RAMP_TICKS).coerceIn(0.0, 1.0)
                val interval = (START_INTERVAL - (START_INTERVAL - 1.0) * progress)
                    .toLong()
                    .coerceAtLeast(1L)

                val amount = minOf(1.0f, current - 1.0f)
                if (amount > 0.0f) {
                    val before = entity.health
                    Mishap.trulyHurt(entity, crucioSource(entity), amount)
                    if (entity.health >= before) {
                        // 末影龙之类的 Boss 会拒绝非玩家来源的伤害，这里兜底直接扣血。
                        // 因为 amount 最多只扣到 1 点，所以不会致死。
                        entity.health = (before - amount).coerceAtLeast(1.0f)
                    }
                    state.lastHealth = entity.health
                }
                state.nextDamage = now + interval
            } else {
                state.nextDamage = now + 1L
            }
        }

        // 3. 非玩家生物：清除目标，并每秒（±0.5 秒）随机换个方向乱走。
        //    生命 ≤1 时也继续乱走——配合 -90% 的移动速度，看起来就是走不动、在原地挣扎。
        if (entity is Mob && now >= state.nextWander) {
            state.nextWander = now + 20L + level.random.nextInt(21) - 10L
            if (!entity.isNoAi) {
                entity.target = null
                val angle = level.random.nextDouble() * Math.PI * 2.0
                val distance = 3 + level.random.nextInt(5)
                entity.navigation.moveTo(
                    entity.x + cos(angle) * distance,
                    entity.y,
                    entity.z + sin(angle) * distance,
                    1.0,
                )
            }
        }

        // 4. 持续的“痛苦音效”：用生物自己的受伤音效。
        //    getHurtSound 是 protected 的，已在 hexmedia.accesswidener 里开放。
        if (HexmediaServerConfig.config.crucioSound && now >= state.nextCry) {
            state.nextCry = now + CRY_INTERVAL
            val hurtSound = entity.getHurtSound(crucioSource(entity))
            level.playSound(
                null,
                entity.x, entity.y, entity.z,
                hurtSound,
                SoundSource.AMBIENT,
                1.0f, 1.0f,
            )
        }

        // 5. 生命 ≤1：进入“瘫痪”状态。
        if (entity.health <= 1.0f) {
            if (!state.lockedDown) {
                state.lockedDown = true
                level.playSound(
                    null,
                    entity.x, entity.y, entity.z,
                    SoundEvents.ALLAY_DEATH,
                    SoundSource.AMBIENT,
                    1.0f, 1.0f,
                )
                lockDown(entity, state)
            } else {
                when (entity) {
                    // 持续清掉攻击目标；移动速度只剩 10%，它只能缓慢地挣扎着挪动。
                    is Mob -> entity.target = null
                    // 缓慢 II 需要持续刷新
                    is ServerPlayer -> if (now % 20L == 0L) {
                        entity.addEffect(MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 1, false, false))
                    }
                }
            }
        }
    }

    /**
     * 牛奶会调用 removeAllEffects，这里把钻心剜骨按剩余时间加回去，
     * 其它效果正常被清除。返回原方法的返回值。
     */
    fun cleanseExceptCrucio(entity: LivingEntity): Boolean {
        val instance = entity.getEffect(this) ?: return entity.removeAllEffects()
        val duration = instance.duration
        val amplifier = instance.amplifier
        val ambient = instance.isAmbient
        val visible = instance.isVisible

        // 先把状态摘出来，避免 removeAllEffects 触发 removeAttributeModifiers 时把 noAi 等恢复掉；
        // 重新挂上之后再放回去，进度不会丢。
        val saved = states.remove(entity)
        val removed = entity.removeAllEffects()
        entity.addEffect(MobEffectInstance(this, duration, amplifier, ambient, visible))
        if (saved != null) {
            saved.lockedDown = false
            states[entity] = saved
        }
        return removed
    }

    /** 构造“真实伤害”的伤害源（数据在 data/hexmedia/damage_type/crucio.json）。 */
    private fun crucioSource(entity: LivingEntity): DamageSource {
        val holder = entity.level()
            .registryAccess()
            .registryOrThrow(Registries.DAMAGE_TYPE)
            .getHolderOrThrow(HexmediaDamageTypes.CRUCIO)
        return DamageSource(holder)
    }

    private fun lockDown(entity: LivingEntity, state: State) {
        if (entity is Mob) {
            // 移动速度 -90%：自己走得很慢，像在原地挣扎；配合每 0.5~1.5 秒的随机转向，
            // 看起来就是走不动但还在乱动。不用 setNoAi，所以被推动、被传送、
            // 被驱动法术移动都仍然有效。
            val attribute = entity.getAttribute(Attributes.MOVEMENT_SPEED)
            if (attribute != null && state.speedModifier == null) {
                val modifier = AttributeModifier(
                    "hexmedia:crucio_lock",
                    -0.9,
                    AttributeModifier.Operation.MULTIPLY_TOTAL,
                )
                attribute.addTransientModifier(modifier)
                state.speedModifier = modifier
            }
            entity.target = null
        } else if (entity is ServerPlayer) {
            state.hadSlownessBefore = entity.getEffect(MobEffects.MOVEMENT_SLOWDOWN) != null
            entity.addEffect(MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 1, false, false))

            val abilities = entity.abilities
            if (!entity.isCreative && !entity.isSpectator && abilities.mayfly) {
                state.mayflyBefore = abilities.mayfly
                state.wasFlying = abilities.flying
                abilities.mayfly = false
                abilities.flying = false
                entity.onUpdateAbilities()
            }
        }
    }

    private fun restore(entity: LivingEntity, state: State) {
        if (entity is Mob) {
            state.speedModifier?.let { modifier ->
                entity.getAttribute(Attributes.MOVEMENT_SPEED)?.removeModifier(modifier)
            }
        } else if (entity is ServerPlayer) {
            if (!state.hadSlownessBefore) {
                entity.removeEffect(MobEffects.MOVEMENT_SLOWDOWN)
            }
            state.mayflyBefore?.let {
                val abilities = entity.abilities
                abilities.mayfly = true
                // 不恢复 flying：效果结束时人通常已经落地（或者摔死了）。
                abilities.flying = false
                entity.onUpdateAbilities()
            }
        }
    }
}

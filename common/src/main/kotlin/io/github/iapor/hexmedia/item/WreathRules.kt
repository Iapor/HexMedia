package io.github.iapor.hexmedia.item

import at.petrak.hexcasting.common.lib.HexAttributes
import io.github.iapor.hexmedia.registry.HexmediaDamageTypes
import at.petrak.hexcasting.common.lib.HexDamageTypes
import net.minecraft.tags.DamageTypeTags
import net.minecraft.world.damagesource.DamageSource
import net.minecraft.world.damagesource.DamageTypes
import net.minecraft.world.effect.MobEffectCategory
import net.minecraft.world.entity.ai.attributes.AttributeModifier
import net.minecraft.world.entity.player.Player
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/** 花环的伤害与效果规则。 */
object WreathRules {
    private val RETALIATION_COOLDOWN = ConcurrentHashMap<UUID, Long>()

    /** 媒质消耗修饰符的固定 UUID。 */
    private val MEDIA_CONSUMPTION_ID: UUID = UUID.fromString("7a1c0e2f-3b4d-4e5f-8a9b-0c1d2e3f4a5b")

    /**
     * 是否属于「一般伤害」：吃基础减伤、并给花环充能。
     * 排除真实伤害、虚空、/kill、咒法学烧血、钻心剜骨的伤害。
     */
    @JvmStatic
    fun isReducible(source: DamageSource): Boolean {
        val holder = source.typeHolder()
        if (holder.`is`(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false
        if (holder.`is`(DamageTypes.GENERIC_KILL)) return false
        if (holder.`is`(DamageTypes.FELL_OUT_OF_WORLD)) return false
        if (holder.`is`(HexDamageTypes.OVERCAST)) return false
        if (holder.`is`(HexmediaDamageTypes.CRUCIO)) return false
        return true
    }

    /** 负面（HARMFUL）效果数量。 */
    @JvmStatic
    fun harmfulEffectCount(player: Player): Int =
        player.activeEffects.count { it.effect.category == MobEffectCategory.HARMFUL }

    /** 正面或中性（非 HARMFUL）效果数量。 */
    @JvmStatic
    fun beneficialOrNeutralEffectCount(player: Player): Int =
        player.activeEffects.count { it.effect.category != MobEffectCategory.HARMFUL }

    /** 反击挂钻心剜骨的 1 秒冷却是否就绪。 */
    @JvmStatic
    fun canRetaliate(player: Player): Boolean {
        val last = RETALIATION_COOLDOWN[player.uuid] ?: return true
        return player.level().gameTime - last >= 20L
    }

    @JvmStatic
    fun markRetaliation(player: Player) {
        RETALIATION_COOLDOWN[player.uuid] = player.level().gameTime
    }

    /**
     * 每 tick 更新「每有一个正面/中性效果 -5% 媒质消耗」的属性修饰符，最多 -50%。
     * 不戴花环时移除。
     */
    @JvmStatic
    fun updateMediaConsumption(player: Player) {
        if (player.level().isClientSide) return
        val attribute = player.getAttribute(HexAttributes.MEDIA_CONSUMPTION_MODIFIER) ?: return
        attribute.removeModifier(MEDIA_CONSUMPTION_ID)
        if (!WreathOfTormentItem.isWearing(player)) return
        val count = beneficialOrNeutralEffectCount(player)
        if (count <= 0) return
        val value = -0.05 * minOf(count, 10)
        attribute.addTransientModifier(
            AttributeModifier(
                MEDIA_CONSUMPTION_ID,
                "hexmedia:wreath_media_consumption",
                value,
                AttributeModifier.Operation.MULTIPLY_TOTAL,
            ),
        )
    }
}

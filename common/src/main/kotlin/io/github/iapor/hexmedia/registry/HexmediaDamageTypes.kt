package io.github.iapor.hexmedia.registry

import io.github.iapor.hexmedia.Hexmedia
import net.minecraft.core.registries.Registries
import net.minecraft.resources.ResourceKey
import net.minecraft.world.damagesource.DamageType

/** HexMedia 自定义的伤害类型（数据在 data/hexmedia/damage_type/ 下）。 */
object HexmediaDamageTypes {
    /**
     * 钻心剜骨的伤害：真实伤害，绕过护甲（由 minecraft:bypasses_armor 标签决定），
     * 并且施法时用 Mishap.trulyHurt 注入以绕过无敌帧。
     */
    val CRUCIO: ResourceKey<DamageType> = ResourceKey.create(Registries.DAMAGE_TYPE, Hexmedia.id("crucio"))
}

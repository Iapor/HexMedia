package io.github.iapor.hexmedia.registry

import io.github.iapor.hexmedia.mob_effect.CrucioCursedEffect
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.world.effect.MobEffect

/** HexMedia 的 MobEffect 注册表。 */
object HexmediaEffects : HexmediaRegistrar<MobEffect>(
    Registries.MOB_EFFECT,
    { BuiltInRegistries.MOB_EFFECT },
) {
    /** 钻心剜骨：负面效果，见 [CrucioCursedEffect]。 */
    val CRUCIO_CURSED = register("crucio_cursed") { CrucioCursedEffect }
}

package io.github.iapor.hexmedia.forge

import io.github.iapor.hexmedia.mob_effect.CrucioCursedEffect
import net.minecraftforge.event.entity.living.MobEffectEvent

object ForgeHexmediaEvents {
    /**
     * Forge 的牛奶走 LivingEntity#curePotionEffects -> MobEffectEvent.Remove。
     * 取消这个事件就能让钻心剜骨不被牛奶解除（其他效果正常清除）。
     */
    fun onEffectRemove(event: MobEffectEvent.Remove) {
        if (event.effectInstance?.effect === CrucioCursedEffect) {
            event.isCanceled = true
        }
    }
}

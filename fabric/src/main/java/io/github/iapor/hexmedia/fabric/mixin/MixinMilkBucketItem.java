package io.github.iapor.hexmedia.fabric.mixin;

import io.github.iapor.hexmedia.mob_effect.CrucioCursedEffect;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.MilkBucketItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Fabric 的牛奶会调用 LivingEntity#removeAllEffects。
 * 把这次调用换成“清除除钻心剜骨以外的所有效果”，让钻心剜骨不能被牛奶解除。
 * （Forge 的牛奶走 MobEffectEvent.Remove，由 ForgeHexmediaEvents 处理。）
 */
@Mixin(MilkBucketItem.class)
public abstract class MixinMilkBucketItem {
    @Redirect(
        method = "finishUsingItem",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;removeAllEffects()Z")
    )
    private boolean hexmedia$keepCrucio(LivingEntity entity) {
        return CrucioCursedEffect.INSTANCE.cleanseExceptCrucio(entity);
    }
}

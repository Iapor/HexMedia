package io.github.iapor.hexmedia.mixin;

import at.petrak.hexcasting.api.HexAPI;
import at.petrak.hexcasting.api.casting.eval.env.PlayerBasedCastEnv;
import at.petrak.hexcasting.api.player.Sentinel;
import io.github.iapor.hexmedia.item.WreathOfTormentItem;
import io.github.iapor.hexmedia.mob_effect.CrucioCursedEffect;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 戴着苦痛花环且身上有钻心剜骨时，施法范围 +32 格。
 * isVecInRangeEnvironment 直接用 ambitRadius 字段而不是 getAmbitRadius()，
 * 所以这里在方法开头重算范围。
 */
@Mixin(value = PlayerBasedCastEnv.class, remap = false)
public abstract class MixinPlayerBasedCastEnv {
    @Shadow
    @Final
    protected ServerPlayer caster;

    @Shadow
    private double ambitRadius;

    @Shadow
    private double sentinelRadius;

    @Inject(method = "getAmbitRadius", at = @At("RETURN"), cancellable = true)
    private void hexmedia$crucioAmbit(CallbackInfoReturnable<Double> cir) {
        if (isBoosted()) {
            cir.setReturnValue(cir.getReturnValue() + 32.0);
        }
    }

    @Inject(method = "isVecInRangeEnvironment", at = @At("HEAD"), cancellable = true)
    private void hexmedia$crucioRange(Vec3 vec, CallbackInfoReturnable<Boolean> cir) {
        if (!isBoosted()) return;
        Sentinel sentinel = HexAPI.instance().getSentinel(caster);
        if (sentinel != null
            && sentinel.extendsRange()
            && caster.level().dimension() == sentinel.dimension()
            && vec.distanceToSqr(sentinel.position()) <= sentinelRadius * sentinelRadius + 1.0E-11) {
            cir.setReturnValue(true);
            return;
        }
        double range = ambitRadius + 32.0;
        cir.setReturnValue(vec.distanceToSqr(caster.position()) <= range * range + 1.0E-11);
    }

    private boolean isBoosted() {
        return caster.hasEffect(CrucioCursedEffect.INSTANCE) && WreathOfTormentItem.isWearing(caster);
    }
}

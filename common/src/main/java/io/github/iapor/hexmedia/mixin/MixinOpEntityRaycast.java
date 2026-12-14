package io.github.iapor.hexmedia.mixin;

import at.petrak.hexcasting.api.casting.OperatorUtils;
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment;
import at.petrak.hexcasting.api.casting.iota.Iota;
import at.petrak.hexcasting.api.casting.iota.NullIota;
import at.petrak.hexcasting.common.casting.actions.raycast.OpEntityRaycast;
import io.github.iapor.hexmedia.item.WreathOfTormentItem;
import io.github.iapor.hexmedia.mob_effect.CrucioCursedEffect;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/**
 * raycast/entity 不走 ClipContext，而是直接用 Action.raycastEnd（固定 32 格）+
 * 实体包围盒裁剪。这里对「戴花环 + 有钻心剜骨」的施法者按同样逻辑重跑一遍，
 * 把终点延长到 64 格。
 */
@Mixin(value = OpEntityRaycast.class, remap = false)
public abstract class MixinOpEntityRaycast {
    @Inject(method = "execute", at = @At("HEAD"), cancellable = true)
    private void hexmedia$extendEntityRaycast(
        List<Iota> args,
        CastingEnvironment env,
        CallbackInfoReturnable<List<Iota>> cir
    ) {
        if (!(env.getCastingEntity() instanceof Player player)) return;
        if (!player.hasEffect(CrucioCursedEffect.INSTANCE) || !WreathOfTormentItem.isWearing(player)) return;

        Vec3 origin = OperatorUtils.getVec3(args, 0, 2);
        Vec3 look = OperatorUtils.getVec3(args, 1, 2);
        Vec3 end = origin.add(look.normalize().scale(64.0));
        env.assertVecInRange(origin);

        EntityHitResult hit = OpEntityRaycast.INSTANCE.getEntityHitResult(
            env.getCastingEntity(),
            env.getWorld(),
            origin,
            end,
            new AABB(origin, end),
            entity -> true,
            1_000_000.0
        );
        if (hit != null && env.isEntityInRange(hit.getEntity())) {
            cir.setReturnValue(OperatorUtils.getAsActionResult(hit.getEntity()));
        } else {
            cir.setReturnValue(List.of(new NullIota()));
        }
    }
}

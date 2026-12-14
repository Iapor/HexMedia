package io.github.iapor.hexmedia.mixin;

import io.github.iapor.hexmedia.block.MediaBarrierBlock;
import io.github.iapor.hexmedia.item.WreathOfTormentItem;
import io.github.iapor.hexmedia.mob_effect.CrucioCursedEffect;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 视线追踪（hexcasting 的 raycast / raycast/axis，以及原版的方块选取）用的是
 * ClipContext，而 ClipContext 会带上传入的实体（施法者）的 CollisionContext。
 * 如果施法者是已启蒙玩家或被剥离意识的生物，媒质屏障就会返回空碰撞形状，
 * 导致射线直接穿过去。
 *
 * 这里只对媒质屏障做处理：取形状时强制用空上下文，于是射线永远打到完整方块。
 * 实体移动走的是另一条路径（Entity#move -> getBlockCollisions），不受影响。
 */
@Mixin(ClipContext.class)
public abstract class MixinClipContext {
    @Shadow
    @Final
    @Mutable
    private Vec3 to;

    /**
     * 戴着苦痛花环且有钻心剜骨时，把 hexcasting 的 32 格射线延长到 64 格。
     * hexcasting 的 raycast / raycast/axis 用 ClipContext 做方块追踪，
     * 这里在构造完成时把终点按原方向延长一倍。
     */
    @Inject(method = "<init>", at = @At("RETURN"))
    private void hexmedia$extendCrucioRaycast(
        Vec3 from,
        Vec3 to,
        ClipContext.Block block,
        ClipContext.Fluid fluid,
        Entity entity,
        CallbackInfo ci
    ) {
        if (!(entity instanceof Player player)) return;
        if (!player.hasEffect(CrucioCursedEffect.INSTANCE) || !WreathOfTormentItem.isWearing(player)) return;
        if (block != ClipContext.Block.COLLIDER) return;
        Vec3 delta = to.subtract(from);
        if (Math.abs(delta.length() - 32.0) > 0.01) return;
        this.to = from.add(delta.normalize().scale(64.0));
    }

    @Inject(method = "getBlockShape", at = @At("HEAD"), cancellable = true)
    private void hexmedia$mediaBarrierRaycastShape(
        BlockState state,
        BlockGetter level,
        BlockPos pos,
        CallbackInfoReturnable<VoxelShape> cir
    ) {
        if (state.getBlock() instanceof MediaBarrierBlock) {
            cir.setReturnValue(state.getCollisionShape(level, pos, CollisionContext.empty()));
        }
    }
}

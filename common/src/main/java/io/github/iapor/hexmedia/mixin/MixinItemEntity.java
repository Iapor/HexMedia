package io.github.iapor.hexmedia.mixin;

import io.github.iapor.hexmedia.item.WreathOfTormentItem;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * 花环的物品实体自然消失时间改为 60000 tick（原版是 6000）。
 * 只对花环生效，其他物品不受影响。
 */
@Mixin(ItemEntity.class)
public abstract class MixinItemEntity {
    @Shadow
    private int age;

    @Redirect(
        method = "tick",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/item/ItemEntity;discard()V")
    )
    private void hexmedia$keepWreath(ItemEntity self) {
        if (self.getItem().getItem() instanceof WreathOfTormentItem && this.age < 60000) {
            return;
        }
        self.discard();
    }
}

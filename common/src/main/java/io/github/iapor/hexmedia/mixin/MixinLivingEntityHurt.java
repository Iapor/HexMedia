package io.github.iapor.hexmedia.mixin;

import at.petrak.hexcasting.api.misc.MediaConstants;
import io.github.iapor.hexmedia.item.WreathOfTormentItem;
import io.github.iapor.hexmedia.item.WreathRules;
import io.github.iapor.hexmedia.mob_effect.CrucioCursedEffect;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 荆棘之冠的伤害相关效果：
 * - 受到一般伤害时按原始伤害 +2 粉/点；造成伤害时同样 +2 粉/点；
 * - 受到任何伤害时获得力量 II / 迅捷 I / 急迫 II 各 10 秒；
 * - 受到伤害时给伤害来源挂 6 秒钻心剜骨（1 秒冷却，无来源不处理）；
 * - 减伤 = 50% + 每个负面效果 10%，上限 90%；
 * - 击杀带有钻心剜骨的目标时，按 min(最大生命, 100) * 3 粉充能。
 *
 * 免死在 MixinServerPlayerDie（必须拦 ServerPlayer.die）。
 */
@Mixin(LivingEntity.class)
public abstract class MixinLivingEntityHurt {
    @Redirect(
        method = "hurt",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;actuallyHurt(Lnet/minecraft/world/damagesource/DamageSource;F)V"
        )
    )
    private void hexmedia$wreathHurt(LivingEntity self, DamageSource source, float amount) {
        if (self instanceof Player player && WreathOfTormentItem.isWearing(player)) {
            // (4) 受到任何伤害都获得增益
            player.forceAddEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 200, 1), null);
            player.forceAddEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 200, 0), null);
            player.forceAddEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 200, 1), null);

            // (2) 给伤害来源挂钻心剜骨，1 秒冷却；无来源或自己则不处理
            Entity attacker = source.getEntity();
            if (attacker instanceof LivingEntity living && attacker != player && WreathRules.canRetaliate(player)) {
                living.forceAddEffect(new MobEffectInstance(CrucioCursedEffect.INSTANCE, 120, 0), null);
                WreathRules.markRetaliation(player);
            }

            // (3) 减伤：基础 50% + 每个负面效果 10%，上限 90%
            if (WreathRules.isReducible(source)) {
                WreathOfTormentItem.addMedia(
                    player.getItemBySlot(EquipmentSlot.HEAD),
                    (long) (amount * 2.0f * MediaConstants.DUST_UNIT)
                );
                double reduction = Math.min(0.5 + 0.1 * WreathRules.harmfulEffectCount(player), 0.9);
                self.actuallyHurt(source, (float) (amount * (1.0 - reduction)));
                return;
            }
        }

        // 佩戴者造成的伤害也按原始伤害充能
        Entity attacker = source.getEntity();
        if (attacker instanceof Player attackerPlayer && WreathOfTormentItem.isWearing(attackerPlayer)) {
            WreathOfTormentItem.addMedia(
                attackerPlayer.getItemBySlot(EquipmentSlot.HEAD),
                (long) (amount * 2.0f * MediaConstants.DUST_UNIT)
            );
        }
        self.actuallyHurt(source, amount);
    }

    @Inject(method = "die", at = @At("HEAD"))
    private void hexmedia$wreathKill(DamageSource source, CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (!self.hasEffect(CrucioCursedEffect.INSTANCE)) return;
        Entity killer = source.getEntity();
        if (killer instanceof ServerPlayer player && WreathOfTormentItem.isWearing(player)) {
            long dust = (long) (Math.min(self.getMaxHealth(), 100.0f) * 3.0f);
            WreathOfTormentItem.addMedia(
                player.getItemBySlot(EquipmentSlot.HEAD),
                dust * MediaConstants.DUST_UNIT
            );
        }
    }
}

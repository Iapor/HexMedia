package io.github.iapor.hexmedia.mixin;

import at.petrak.hexcasting.api.misc.MediaConstants;
import io.github.iapor.hexmedia.item.WreathOfTormentItem;
import io.github.iapor.hexmedia.mob_effect.CrucioCursedEffect;
import net.minecraft.advancements.Advancement;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 荆棘之冠的免死。
 *
 * 必须注入 ServerPlayer.die 的 HEAD：玩家死亡走的是 ServerPlayer 的重写，
 * LivingEntity.die 被调用时死亡包/掉落已经处理过了，拦不住。
 */
@Mixin(ServerPlayer.class)
public abstract class MixinServerPlayerDie {
    @Inject(method = "die", at = @At("HEAD"), cancellable = true)
    private void hexmedia$wreathDeathSave(DamageSource source, CallbackInfo ci) {
        ServerPlayer player = (ServerPlayer) (Object) this;
        if (!WreathOfTormentItem.isWearing(player)) return;
        // 只有身上有钻心剜骨时才会触发免死
        if (!player.hasEffect(CrucioCursedEffect.INSTANCE)) return;
        // /kill 和虚空不触发
        if (source.typeHolder().is(DamageTypes.GENERIC_KILL)
            || source.typeHolder().is(DamageTypes.FELL_OUT_OF_WORLD)) {
            return;
        }

        ItemStack wreath = player.getItemBySlot(EquipmentSlot.HEAD);
        long cost = 600L * MediaConstants.DUST_UNIT;
        if (WreathOfTormentItem.storedMedia(wreath) < cost) return;

        WreathOfTormentItem.addMedia(wreath, -cost);
        ci.cancel();
        player.setHealth(1.0f);
        // 瞬间治疗 I
        player.forceAddEffect(new MobEffectInstance(MobEffects.HEAL, 1, 0), null);
        // 抗火 40 秒
        player.forceAddEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 800, 0), null);
        // 生命恢复 II 45 秒
        player.forceAddEffect(new MobEffectInstance(MobEffects.REGENERATION, 900, 1), null);
        // 伤害吸收 II 5 秒
        player.forceAddEffect(new MobEffectInstance(MobEffects.ABSORPTION, 100, 1), null);

        if (player.level() instanceof ServerLevel level) {
            level.sendParticles(
                ParticleTypes.TOTEM_OF_UNDYING,
                player.getX(), player.getY() + 1.0, player.getZ(),
                30, 0.5, 0.5, 0.5, 0.1
            );
            level.playSound(
                null,
                player.getX(), player.getY(), player.getZ(),
                SoundEvents.TOTEM_USE, SoundSource.PLAYERS,
                1.0f, 1.0f
            );
        }

        // 触发原版「超越生死」进度
        MinecraftServer server = player.getServer();
        if (server != null) {
            Advancement advancement = server.getAdvancements()
                .getAdvancement(new ResourceLocation("minecraft", "adventure/totem_of_undying"));
            if (advancement != null) {
                player.getAdvancements().award(advancement, "used_totem");
            }
        }
    }
}

package io.github.iapor.hexmedia.item

import at.petrak.hexcasting.api.item.MediaHolderItem
import at.petrak.hexcasting.api.misc.MediaConstants
import at.petrak.hexcasting.common.lib.HexAttributes
import com.google.common.collect.ImmutableMultimap
import com.google.common.collect.Multimap
import net.minecraft.ChatFormatting
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerPlayer
import net.minecraft.sounds.SoundEvents
import net.minecraft.tags.DamageTypeTags
import net.minecraft.world.damagesource.DamageSource
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.ai.attributes.Attribute
import net.minecraft.world.entity.ai.attributes.AttributeModifier
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ArmorItem
import net.minecraft.world.item.ArmorMaterial
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.TooltipFlag
import net.minecraft.world.item.crafting.Ingredient
import net.minecraft.world.level.Level
import java.util.UUID

/** 受难者的苦痛花环的盔甲材质。贴图：textures/models/armor/wreath_of_torment_layer_1.png。 */
object WreathArmorMaterial : ArmorMaterial {
    override fun getDurabilityForType(type: ArmorItem.Type): Int = 0
    override fun getDefenseForType(type: ArmorItem.Type): Int = if (type == ArmorItem.Type.HELMET) 10 else 0
    override fun getEnchantmentValue(): Int = 0
    override fun getEquipSound() = SoundEvents.ARMOR_EQUIP_GENERIC
    override fun getRepairIngredient(): Ingredient = Ingredient.EMPTY
    override fun getName(): String = "wreath_of_torment"
    override fun getToughness(): Float = 4.0f
    override fun getKnockbackResistance(): Float = 0.0f
}

/**
 * 受难者的苦痛花环（wreath_of_torment）。
 *
 * - 稀有的头盔，10 护甲 / 4 韧性，无耐久；
 * - 物品实体不会被爆炸/熔岩摧毁，自然消失 60000 tick；
 * - 只有拿到「解离」进度的玩家戴上有增益；
 * - 内部媒质库类似电池，但优先级更高、不能靠充能补充，只能靠伤害积累。
 */
class WreathOfTormentItem(properties: Item.Properties) :
    ArmorItem(WreathArmorMaterial, ArmorItem.Type.HELMET, properties), MediaHolderItem {

    override fun canBeDepleted(): Boolean = false

    /** 不会被爆炸摧毁。 */
    override fun canBeHurtBy(source: DamageSource): Boolean =
        !source.`is`(DamageTypeTags.IS_EXPLOSION) && super.canBeHurtBy(source)

    /** 戴在头上时额外 +33% 咒术网格大小（hexcasting:grid_zoom）。 */
    override fun getDefaultAttributeModifiers(slot: EquipmentSlot): Multimap<Attribute, AttributeModifier> {
        val builder = ImmutableMultimap.builder<Attribute, AttributeModifier>()
        builder.putAll(super.getDefaultAttributeModifiers(slot))
        if (slot == EquipmentSlot.HEAD) {
            builder.put(
                HexAttributes.GRID_ZOOM,
                AttributeModifier(
                    GRID_ZOOM_ID,
                    "hexmedia:wreath_grid_zoom",
                    0.33,
                    AttributeModifier.Operation.MULTIPLY_TOTAL,
                ),
            )
        }
        return builder.build()
    }

    // ---- 媒质库 ----

    override fun getMedia(stack: ItemStack): Long = storedMedia(stack)

    override fun getMaxMedia(stack: ItemStack): Long = MAX_MEDIA

    override fun setMedia(stack: ItemStack, media: Long) = writeMedia(stack, media)

    override fun canProvideMedia(stack: ItemStack): Boolean = true

    /** 不能被充能法术补充。 */
    override fun canRecharge(stack: ItemStack): Boolean = false

    override fun insertMedia(stack: ItemStack, amount: Long, simulate: Boolean): Long = amount

    /** 电池是 4000，数值越小越先被消耗；3500 让它排在水晶粉之后、电池之前。 */
    override fun getConsumptionPriority(stack: ItemStack): Int = 3500

    override fun isBarVisible(stack: ItemStack): Boolean = storedMedia(stack) > 0

    override fun getBarWidth(stack: ItemStack): Int =
        ((storedMedia(stack).toDouble() / MAX_MEDIA) * 13.0).toInt().coerceIn(0, 13)

    override fun getBarColor(stack: ItemStack): Int = 0x9B5DE5

    override fun appendHoverText(stack: ItemStack, level: Level?, tooltip: MutableList<Component>, flag: TooltipFlag) {
        super.appendHoverText(stack, level, tooltip, flag)
        // 物品名下方的灰色说明
        for (line in 1..6) {
            tooltip.add(
                Component.translatable("item.hexmedia.wreath_of_torment.desc.$line")
                    .withStyle(ChatFormatting.GRAY),
            )
        }
        val stored = storedMedia(stack)
        val mediaText = Component.literal(String.format("%,d", stored / MediaConstants.DUST_UNIT))
            .withStyle(ChatFormatting.LIGHT_PURPLE)
        val maxText = Component.literal(String.format("%,d", MAX_MEDIA / MediaConstants.DUST_UNIT))
            .withStyle(ChatFormatting.LIGHT_PURPLE)
        val percentText = Component.literal("${stored * 100 / MAX_MEDIA}%")
            .withStyle(ChatFormatting.LIGHT_PURPLE)
        tooltip.add(
            Component.translatable(
                "item.hexmedia.wreath_of_torment.media",
                mediaText, maxText, percentText,
            ),
        )
    }

    override fun inventoryTick(stack: ItemStack, level: Level, entity: Entity, slotId: Int, selected: Boolean) {
        super.inventoryTick(stack, level, entity, slotId, selected)
        if (level.isClientSide || entity !is ServerPlayer) return
        if (entity.getItemBySlot(EquipmentSlot.HEAD) !== stack) return
        // 只有拿到解离进度的玩家才能戴；其他人自动取下
        if (hasDissociation(entity)) return
        val copy = stack.copy()
        entity.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY)
        if (!entity.inventory.add(copy)) {
            entity.drop(copy, false)
        }
    }

    companion object {
        /** 666666 粉。 */
        const val MAX_MEDIA: Long = 666_666L * 10_000L
        private const val TAG_MEDIA = "hexmedia:media"

        /** 网格缩放修饰符的固定 UUID。 */
        private val GRID_ZOOM_ID: UUID = UUID.fromString("6d1f4f4e-2f6a-4c1e-9c3d-9a1b2c3d4e5f")

        @JvmStatic
        fun storedMedia(stack: ItemStack): Long = stack.tag?.getLong(TAG_MEDIA) ?: 0L

        @JvmStatic
        fun writeMedia(stack: ItemStack, media: Long) {
            stack.orCreateTag.putLong(TAG_MEDIA, media.coerceIn(0L, MAX_MEDIA))
        }

        @JvmStatic
        fun addMedia(stack: ItemStack, media: Long) {
            writeMedia(stack, storedMedia(stack) + media)
        }

        /** 实体头上是否戴着花环。 */
        @JvmStatic
        fun isWearing(entity: Entity): Boolean =
            entity is Player && entity.getItemBySlot(EquipmentSlot.HEAD).item is WreathOfTormentItem

        @JvmStatic
        fun hasDissociation(player: ServerPlayer): Boolean {
            val server = player.server ?: return false
            val advancement = server.advancements.getAdvancement(ResourceLocation("hexmedia", "dissociation")) ?: return false
            return player.advancements.getOrStartProgress(advancement).isDone
        }
    }
}

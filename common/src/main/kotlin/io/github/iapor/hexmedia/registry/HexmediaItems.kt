package io.github.iapor.hexmedia.registry

import io.github.iapor.hexmedia.item.WreathOfTormentItem
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.world.item.BlockItem
import net.minecraft.world.item.Item
import net.minecraft.world.item.Rarity

/** HexMedia 的物品注册表。 */
object HexmediaItems : HexmediaRegistrar<Item>(
    Registries.ITEM,
    { BuiltInRegistries.ITEM },
) {
    /** 媒质屏障的物品形式（需要方块先注册）。 */
    val MEDIA_BARRIER = register("media_barrier") {
        BlockItem(HexmediaBlocks.MEDIA_BARRIER.value, Item.Properties())
    }

    /** 受难者的苦痛花环：稀有、不可堆叠、防火。 */
    val WREATH_OF_TORMENT = register("wreath_of_torment") {
        WreathOfTormentItem(
            Item.Properties()
                .stacksTo(1)
                .rarity(Rarity.RARE)
                .fireResistant(),
        )
    }
}

package io.github.iapor.hexmedia.registry

import io.github.iapor.hexmedia.block.MediaBarrierBlock
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.SoundType
import net.minecraft.world.level.block.state.BlockBehaviour
import net.minecraft.world.level.material.MapColor
import net.minecraft.world.level.material.PushReaction

/** HexMedia 的方块注册表。 */
object HexmediaBlocks : HexmediaRegistrar<Block>(
    Registries.BLOCK,
    { BuiltInRegistries.BLOCK },
) {
    /** 媒质屏障：硬度 50、爆炸抗性 1200，只让被剥离意识/已启蒙者穿过。 */
    val MEDIA_BARRIER = register("media_barrier") {
        MediaBarrierBlock(
            BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_PURPLE)
                .strength(50.0f, 1200.0f)
                .sound(SoundType.AMETHYST)
                // 活塞推不动
                .pushReaction(PushReaction.BLOCK)
                // 需要正确工具（钻石镐）才能掉落
                .requiresCorrectToolForDrops()
                // “不是固体方块”：不影响红石/生成等把 isSolid 当作判据的逻辑
                .forceSolidOff()
                // 不会窒息
                .isSuffocating { _, _, _ -> false }
                // 自身发出 5 级光
                .lightLevel { 5 },
        )
    }
}

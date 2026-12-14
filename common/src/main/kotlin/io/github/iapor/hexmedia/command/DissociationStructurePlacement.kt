package io.github.iapor.hexmedia.command

import at.petrak.hexcasting.common.blocks.akashic.BlockAkashicRecord
import net.minecraft.core.BlockPos
import net.minecraft.core.Vec3i
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.nbt.NbtIo
import net.minecraft.nbt.NbtUtils
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.state.BlockState

/**
 * 把 data/hexmedia/structures/barriercube.nbt 以给定坐标为中心「替换放置」到世界里。
 * 模板里的阿卡夏记录位于 (13,13,13)，用它来对齐中心。
 */
object DissociationStructurePlacement {
    private val TEMPLATE_ID = ResourceLocation("hexmedia", "structures/barriercube.nbt")

    private var cachedServer: MinecraftServer? = null
    private var cachedStructure: PlacedStructure? = null

    data class PlacedStructure(
        val size: Vec3i,
        val record: BlockPos,
        val blocks: List<Pair<BlockPos, BlockState>>,
    )

    fun get(server: MinecraftServer): PlacedStructure? {
        if (cachedServer === server) return cachedStructure
        cachedServer = server
        cachedStructure = load(server)
        return cachedStructure
    }

    /** 以 center（阿卡夏记录所在位置）为中心，清空 27³ 区域后放置结构。 */
    fun place(level: ServerLevel, center: BlockPos): Boolean {
        val structure = get(level.server) ?: return false
        val origin = center.subtract(structure.record)

        // 先清空整个结构范围，保证周围不会留下旧方块
        for (x in 0 until structure.size.x) {
            for (y in 0 until structure.size.y) {
                for (z in 0 until structure.size.z) {
                    level.setBlock(origin.offset(x, y, z), Blocks.AIR.defaultBlockState(), 2)
                }
            }
        }

        // 再放置模板里的方块
        for ((pos, state) in structure.blocks) {
            level.setBlock(origin.offset(pos), state, 2)
        }
        return true
    }

    private fun load(server: MinecraftServer): PlacedStructure? {
        val resource = server.resourceManager.getResourceStack(TEMPLATE_ID).firstOrNull() ?: return null
        return try {
            resource.open().use { stream ->
                val tag = NbtIo.readCompressed(stream)
                val sizeTag = tag.getList("size", 3)
                val size = Vec3i(sizeTag.getInt(0), sizeTag.getInt(1), sizeTag.getInt(2))

                val lookup = BuiltInRegistries.BLOCK.asLookup()
                val paletteTag = tag.getList("palette", 10)
                val palette = (0 until paletteTag.size).map { i ->
                    NbtUtils.readBlockState(lookup, paletteTag.getCompound(i))
                }

                val blocksTag = tag.getList("blocks", 10)
                val blocks = ArrayList<Pair<BlockPos, BlockState>>(blocksTag.size)
                var record: BlockPos? = null
                for (i in 0 until blocksTag.size) {
                    val block = blocksTag.getCompound(i)
                    val state = palette.getOrNull(block.getInt("state")) ?: continue
                    val posTag = block.getList("pos", 3)
                    val pos = BlockPos(posTag.getInt(0), posTag.getInt(1), posTag.getInt(2))
                    blocks.add(pos to state)
                    if (state.block is BlockAkashicRecord) record = pos
                }

                val core = record ?: return null
                PlacedStructure(size, core, blocks)
            }
        } catch (e: Exception) {
            null
        }
    }
}

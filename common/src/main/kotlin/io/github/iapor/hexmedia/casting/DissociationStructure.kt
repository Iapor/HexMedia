package io.github.iapor.hexmedia.casting

import at.petrak.hexcasting.common.lib.HexBlocks
import io.github.iapor.hexmedia.registry.HexmediaBlocks
import net.minecraft.core.BlockPos
import net.minecraft.core.Vec3i
import net.minecraft.nbt.NbtIo
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerLevel
import net.minecraft.util.RandomSource
import net.minecraft.world.level.block.Blocks
import java.util.Collections

/**
 * 「解离」多方块结构：解析 data/hexmedia/structures/barriercube.nbt。
 *
 * 只比较三类方块（媒质屏障、阿卡夏记录、阿卡夏桥接块），其他位置不管。
 * 结构里必须恰好有一个阿卡夏记录，作为对齐核心。
 */
object DissociationStructure {
    private val TEMPLATE_ID = ResourceLocation("hexmedia", "structures/barriercube.nbt")

    private var cachedServer: MinecraftServer? = null
    private var cachedTemplate: Template? = null

    data class Template(
        val size: Vec3i,
        val barriers: List<BlockPos>,
        val connectors: List<BlockPos>,
        val record: BlockPos,
    ) {
        /** 施法位置处的结构是否匹配。 */
        fun matches(level: ServerLevel, castPos: BlockPos): Boolean {
            if (!level.getBlockState(castPos).`is`(HexBlocks.AKASHIC_RECORD)) return false
            val origin = castPos.subtract(record)
            for (pos in barriers) {
                if (!level.getBlockState(origin.offset(pos)).`is`(HexmediaBlocks.MEDIA_BARRIER.value)) return false
            }
            for (pos in connectors) {
                if (!level.getBlockState(origin.offset(pos)).`is`(HexBlocks.AKASHIC_LIGATURE)) return false
            }
            return true
        }

        /** 打碎 50% 的屏障（打乱后取一半），并把核心换成桥接块。 */
        fun transform(level: ServerLevel, castPos: BlockPos, random: RandomSource): Int {
            val origin = castPos.subtract(record)
            val shuffled = barriers.toMutableList()
            for (i in shuffled.indices.reversed()) {
                val j = random.nextInt(i + 1)
                Collections.swap(shuffled, i, j)
            }
            val count = shuffled.size / 2
            for (i in 0 until count) {
                level.setBlock(origin.offset(shuffled[i]), Blocks.AIR.defaultBlockState(), 2)
            }
            level.setBlockAndUpdate(castPos, HexBlocks.AKASHIC_LIGATURE.defaultBlockState())
            return count
        }
    }

    fun get(server: MinecraftServer): Template? {
        if (cachedServer === server) return cachedTemplate
        cachedServer = server
        cachedTemplate = load(server)
        return cachedTemplate
    }

    private fun load(server: MinecraftServer): Template? {
        val resource = server.resourceManager.getResourceStack(TEMPLATE_ID).firstOrNull() ?: return null
        return try {
            resource.open().use { stream ->
                val tag = NbtIo.readCompressed(stream)
                val sizeTag = tag.getList("size", 3)
                val size = Vec3i(sizeTag.getInt(0), sizeTag.getInt(1), sizeTag.getInt(2))

                val paletteTag = tag.getList("palette", 10)
                val names = (0 until paletteTag.size).map { i -> paletteTag.getCompound(i).getString("Name") }

                val barriers = mutableListOf<BlockPos>()
                val connectors = mutableListOf<BlockPos>()
                var record: BlockPos? = null

                val blocksTag = tag.getList("blocks", 10)
                for (i in 0 until blocksTag.size) {
                    val block = blocksTag.getCompound(i)
                    val name = names.getOrNull(block.getInt("state")) ?: continue
                    val posTag = block.getList("pos", 3)
                    val pos = BlockPos(posTag.getInt(0), posTag.getInt(1), posTag.getInt(2))
                    when (name) {
                        "hexmedia:media_barrier" -> barriers.add(pos)
                        "hexcasting:akashic_connector" -> connectors.add(pos)
                        "hexcasting:akashic_record" -> record = pos
                    }
                }

                val core = record ?: return null
                Template(size, barriers, connectors, core)
            }
        } catch (e: Exception) {
            null
        }
    }
}

package io.github.iapor.hexmedia.command

import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.ListTag
import net.minecraft.nbt.StringTag
import net.minecraft.server.MinecraftServer
import net.minecraft.world.level.saveddata.SavedData
import java.util.UUID

/** 记录哪些玩家已经看过「放置解离结构」的首次警告。 */
class PlacementWarningData : SavedData() {
    val warned: MutableSet<UUID> = mutableSetOf()

    override fun save(tag: CompoundTag): CompoundTag {
        val list = ListTag()
        warned.forEach { list.add(StringTag.valueOf(it.toString())) }
        tag.put("warned", list)
        return tag
    }

    companion object {
        private const val NAME = "hexmedia_placement_warnings"

        fun load(tag: CompoundTag): PlacementWarningData {
            val data = PlacementWarningData()
            val list = tag.getList("warned", 8) // TAG_STRING
            for (i in 0 until list.size) {
                runCatching { data.warned.add(UUID.fromString(list.getString(i))) }
            }
            return data
        }

        fun get(server: MinecraftServer): PlacementWarningData =
            server.overworld().dataStorage.computeIfAbsent(::load, { PlacementWarningData() }, NAME)
    }
}

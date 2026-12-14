package io.github.iapor.hexmedia.datagen

import at.petrak.hexcasting.api.casting.ActionRegistryEntry
import at.petrak.hexcasting.api.mod.HexTags
import at.petrak.hexcasting.common.lib.HexRegistries
import io.github.iapor.hexmedia.registry.HexmediaActions
import net.minecraft.core.HolderLookup
import net.minecraft.data.PackOutput
import net.minecraft.data.tags.TagsProvider
import java.util.concurrent.CompletableFuture

/**
 * 图案标签的数据生成器。
 *
 * 卓越法术（great spell）需要打上这三个标签：
 * - `HexTags.Actions.CAN_START_ENLIGHTEN`：玩家画出这个图案可以触发「启明」；
 * - `HexTags.Actions.PER_WORLD_PATTERN`：图案按世界随机化（每个世界都不一样）；
 * - `HexTags.Actions.REQUIRES_ENLIGHTENMENT`：只有已经启明的玩家才能施放。
 *
 * 参考：
 * https://github.com/FallingColors/HexMod/blob/871f9387a3e1ccf0231a3e90c31e5d8472d46fde/Common/src/main/java/at/petrak/hexcasting/datagen/tag/HexActionTagProvider.java#L18
 * （ignore the "ersatzActionTag" part, it doesn't seem to be necessary anymore）
 */
class HexmediaActionTags(
    output: PackOutput,
    provider: CompletableFuture<HolderLookup.Provider>,
) : TagsProvider<ActionRegistryEntry>(output, HexRegistries.ACTION, provider) {
    override fun addTags(provider: HolderLookup.Provider) {
        // 目前 HexMedia 的卓越法术：牺牲、钻心剜骨。
        // 以后再加卓越法术时，把它加进这个数组即可。
        for (entry in arrayOf(
            HexmediaActions.SACRIFICE,
            HexmediaActions.CRUCIO,
        )) {
            tag(HexTags.Actions.CAN_START_ENLIGHTEN).add(entry.key)
            tag(HexTags.Actions.PER_WORLD_PATTERN).add(entry.key)
            tag(HexTags.Actions.REQUIRES_ENLIGHTENMENT).add(entry.key)
        }
    }
}

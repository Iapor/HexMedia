package io.github.iapor.hexmedia.casting.actions.spells

import at.petrak.hexcasting.api.casting.ParticleSpray
import at.petrak.hexcasting.api.casting.RenderedSpell
import at.petrak.hexcasting.api.casting.castables.SpellAction
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.getIntBetween
import at.petrak.hexcasting.api.casting.getPositiveIntUnderInclusive
import at.petrak.hexcasting.api.casting.getVec3
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.mishaps.MishapNotEnoughMedia
import at.petrak.hexcasting.api.misc.MediaConstants
import at.petrak.hexcasting.common.lib.HexItems
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.phys.Vec3

/**
 * 构筑媒质晶体（conjure_media_crystal），普通法术。
 *
 * 栈参数：vec, num1, num2 -> 无
 * 在 vec 处生成 num2 个 num1 对应的媒质晶体：
 *   0 -> hexcasting:amethyst_dust（1 粉 = 10000 媒质）
 *   1 -> minecraft:amethyst_shard（5 粉 = 50000 媒质）
 *   2 -> hexcasting:charged_amethyst（10 粉 = 100000 媒质）
 * num2 是 1~640 的整数，生成时按 64 个一堆合并。
 *
 * 消耗：num2 × 单个物品所含的媒质量（取咒法学的 MediaConstants）。
 * 媒质不够时只生成付得起的那部分，然后在生成之后抛「媒质不足」的事故；
 * 如果连一个都付不起，直接抛事故（什么都不生成）。
 * 注意：和咒法学本体的施法流程一样，媒质提取是「先扣后判」，
 * 所以付不起的零头也会被扣掉；如果施法者被抽血抽死，那是本体过度施法的正常结果。
 */
object OpConjureMediaCrystal : SpellAction {
    override val argc = 3

    /** num2 的上限。 */
    private const val MAX_COUNT = 640

    private const val ITEM_DUST = 0
    private const val ITEM_SHARD = 1
    private const val ITEM_CRYSTAL = 2

    override fun execute(args: List<Iota>, env: CastingEnvironment): SpellAction.Result {
        val pos = args.getVec3(0, argc)
        env.assertVecInRange(pos)

        // num1 只接受 0/1/2；num2 只接受 1~640 的整数。
        val kind = args.getIntBetween(1, ITEM_DUST, ITEM_CRYSTAL, argc)
        val count = args.getPositiveIntUnderInclusive(2, MAX_COUNT, argc)

        val item: Item = when (kind) {
            ITEM_DUST -> HexItems.AMETHYST_DUST
            ITEM_SHARD -> Items.AMETHYST_SHARD
            else -> HexItems.CHARGED_AMETHYST
        }
        val unit = when (kind) {
            ITEM_DUST -> MediaConstants.DUST_UNIT
            ITEM_SHARD -> MediaConstants.SHARD_UNIT
            else -> MediaConstants.CRYSTAL_UNIT
        }

        val total = unit * count
        // 先自己抽媒质：实际付得起多少，就决定能生成多少个（可能会烧血，甚至抽死施法者）。
        val paid = total - env.extractMedia(total, true)
        val affordable = (paid / unit).toInt().coerceAtMost(count)

        if (affordable <= 0) {
            // 连一个都付不起：直接事故，什么都不生成。
            throw MishapNotEnoughMedia(total)
        }

        // 生成付得起的那部分（按 64 个一堆合并）。
        spawnStacks(env.world, pos, item, affordable)

        if (affordable < count) {
            // 生成之后附带「媒质不足」的事故。
            throw MishapNotEnoughMedia(total - affordable * unit)
        }

        return SpellAction.Result(
            object : RenderedSpell {
                override fun cast(env: CastingEnvironment) {
                    // 物品已经在 execute 里生成完毕。
                }
            },
            0L,
            listOf(ParticleSpray.cloud(pos, 1.0)),
        )
    }

    /** 按 64 个一堆合并生成物品实体。 */
    private fun spawnStacks(level: ServerLevel, pos: Vec3, item: Item, count: Int) {
        val maxStack = ItemStack(item).maxStackSize
        var remaining = count
        while (remaining > 0) {
            val size = minOf(remaining, maxStack)
            level.addFreshEntity(ItemEntity(level, pos.x, pos.y, pos.z, ItemStack(item, size)))
            remaining -= size
        }
    }
}

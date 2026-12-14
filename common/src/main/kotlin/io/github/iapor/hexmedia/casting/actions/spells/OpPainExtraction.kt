package io.github.iapor.hexmedia.casting.actions.spells

import at.petrak.hexcasting.api.casting.ParticleSpray
import at.petrak.hexcasting.api.casting.RenderedSpell
import at.petrak.hexcasting.api.casting.castables.SpellAction
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.getBlockPos
import at.petrak.hexcasting.api.casting.getLivingEntityButNotArmorStand
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.mishaps.Mishap
import at.petrak.hexcasting.api.casting.mishaps.MishapBadEntity
import at.petrak.hexcasting.api.misc.MediaConstants
import at.petrak.hexcasting.api.utils.asTranslatedComponent
import at.petrak.hexcasting.common.lib.HexBlocks
import at.petrak.hexcasting.common.lib.HexDamageTypes
import at.petrak.hexcasting.xplat.IXplatAbstractions
import io.github.iapor.hexmedia.casting.DissociationStructure
import io.github.iapor.hexmedia.item.WreathOfTormentItem
import io.github.iapor.hexmedia.mob_effect.CrucioCursedEffect
import io.github.iapor.hexmedia.registry.HexmediaItems
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.registries.Registries
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.tags.BlockTags
import net.minecraft.tags.TagKey
import net.minecraft.world.damagesource.DamageSource
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.Mob
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.block.AmethystClusterBlock
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.RotatedPillarBlock
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.Vec3

/**
 * 苦痛剥离（pain_extraction），普通法术。
 *
 * 栈参数：entity, vec3 -> 无
 * 效果：只对「身上还有钻心剜骨、生命 ≤1、且尚未被剥离意识」的目标生效。
 *  - 玩家：造成等同于其最大生命值的伤害（用咒法学过度施法的伤害类型与死亡讯息）。
 *  - 非玩家：剥离其意识（咒法学本体的剥离状态，和「剥离意识」法术一致）。
 * 然后清除钻心剜骨，并把痛苦注入所给方块：
 *  - 紫水晶母岩：调用 120 次随机刻（催生紫水晶）。
 *  - 淬灵晶块：随机把一个相邻的非淬灵晶块替换成淬灵晶块。
 *  - 紫水晶芽：生长到下一阶段（小→中→大→晶簇）。
 *  - 原木（#minecraft:logs）：替换成同方向的启迪原木。
 *  - 石头类方块（#minecraft:base_stone_overworld）：替换成板岩块。
 *  - 其他方块：什么都不做。
 * 消耗：30 份紫水晶粉（只要实体参数有效就扣）。
 */
object OpPainExtraction : SpellAction {
    override val argc = 2

    /** 30 份紫水晶粉。 */
    private const val COST_DUST = 30L

    /** 紫水晶母岩催生用的随机刻次数。 */
    private const val BUDDING_RANDOM_TICKS = 120

    /** 通用「石头」标签；数据在 data/c/tags/blocks/stone.json（同时兼容 Forge）。 */
    private val C_STONE: TagKey<Block> = TagKey.create(Registries.BLOCK, ResourceLocation("c", "stone"))

    override fun execute(args: List<Iota>, env: CastingEnvironment): SpellAction.Result {
        val target = args.getLivingEntityButNotArmorStand(0, argc)
        val pos = args.getBlockPos(1, argc)
        env.assertEntityInRange(target)
        env.assertPosInRange(pos)

        // 只有目标正处于「被钻心剜骨折磨到濒死、且还没被剥离意识」时才有效。
        // 无效生物直接抛事故（不扣粉）。
        val hasCrucio = target.hasEffect(CrucioCursedEffect)
        val lowHealth = target.health <= 1.0f
        val alreadyBrainswept = target is Mob && IXplatAbstractions.INSTANCE.isBrainswept(target)
        if (!hasCrucio || !lowHealth || alreadyBrainswept) {
            throw MishapBadEntity(target, "hexmedia.mishap.crucio_victim".asTranslatedComponent())
        }

        val caster = env.castingEntity
        return SpellAction.Result(
            Spell(target, pos),
            // 戴着花环施法不消耗媒质
            if (caster is Player && WreathOfTormentItem.isWearing(caster)) 0L
            else COST_DUST * MediaConstants.DUST_UNIT,
            listOf(ParticleSpray.cloud(Vec3.atCenterOf(pos), 1.0)),
        )
    }

    /** 结构完整时的「解离」流程：打碎屏障、换核心、发进度、发花环、放音效。 */
    private fun dissolve(
        level: ServerLevel,
        player: ServerPlayer,
        pos: BlockPos,
        template: DissociationStructure.Template,
    ) {
        template.transform(level, pos, level.random)

        val advancement = level.server.advancements.getAdvancement(ResourceLocation("hexmedia", "dissociation"))
        if (advancement != null) {
            player.advancements.award(advancement, "impossible")
        }
        player.giveExperiencePoints(1000)

        val wreath = ItemStack(HexmediaItems.WREATH_OF_TORMENT.value)
        val oldHead = player.getItemBySlot(EquipmentSlot.HEAD)
        player.setItemSlot(EquipmentSlot.HEAD, wreath)
        if (!oldHead.isEmpty) {
            if (!player.inventory.add(oldHead)) {
                player.drop(oldHead, false)
            }
        }

        level.playSound(
            null,
            player.x, player.y, player.z,
            SoundEvents.ALLAY_DEATH,
            SoundSource.PLAYERS,
            1.0f, 1.0f,
        )
        player.removeEffect(CrucioCursedEffect)
    }

    private class Spell(
        private val target: LivingEntity,
        private val pos: BlockPos,
    ) : RenderedSpell {
        override fun cast(env: CastingEnvironment) {
            if (!target.isAlive) return
            val level = env.world

            // 自残到阿卡夏记录上，且结构完整：触发「解离」
            if (target is ServerPlayer && env.castingEntity === target &&
                level.getBlockState(pos).`is`(HexBlocks.AKASHIC_RECORD)
            ) {
                val template = DissociationStructure.get(level.server)
                if (template != null && template.matches(level, pos)) {
                    dissolve(level, target, pos, template)
                    return
                }
            }

            if (target is Player) {
                // 造成等同于最大生命值的伤害；用过度施法的伤害类型，死亡讯息也走本体那套。
                Mishap.trulyHurt(target, overcastSource(level), target.maxHealth)
            } else if (target is Mob) {
                // 剥离意识：和「剥离意识」法术/命令一样，设置咒法学本体的剥离状态。
                IXplatAbstractions.INSTANCE.setBrainsweepAddlData(target)
            }

            target.removeEffect(CrucioCursedEffect)
            applyBlockEffect(level, pos)
        }
    }

    /** 咒法学「过度施法」的伤害来源。 */
    private fun overcastSource(level: ServerLevel): DamageSource {
        val holder = level.registryAccess()
            .registryOrThrow(Registries.DAMAGE_TYPE)
            .getHolderOrThrow(HexDamageTypes.OVERCAST)
        return DamageSource(holder)
    }

    private fun applyBlockEffect(level: ServerLevel, pos: BlockPos) {
        val state = level.getBlockState(pos)
        val block = state.block

        when {
            // 紫水晶母岩：让它随机刻 120 次，催生紫水晶。
            block == Blocks.BUDDING_AMETHYST -> {
                repeat(BUDDING_RANDOM_TICKS) {
                    state.randomTick(level, pos, level.random)
                }
            }

            // 淬灵晶块：随机把一个相邻的非淬灵晶块替换成淬灵晶块（基岩除外）。
            block == HexBlocks.QUENCHED_ALLAY -> {
                val candidates = Direction.values().filter {
                    val neighbor = level.getBlockState(pos.relative(it)).block
                    neighbor != HexBlocks.QUENCHED_ALLAY && neighbor != Blocks.BEDROCK
                }
                if (candidates.isNotEmpty()) {
                    val dir = candidates[level.random.nextInt(candidates.size)]
                    level.setBlockAndUpdate(pos.relative(dir), HexBlocks.QUENCHED_ALLAY.defaultBlockState())
                }
            }

            // 紫水晶芽：生长到下一阶段，保留朝向和水下状态。
            block == Blocks.SMALL_AMETHYST_BUD -> growBud(level, pos, state, Blocks.MEDIUM_AMETHYST_BUD)
            block == Blocks.MEDIUM_AMETHYST_BUD -> growBud(level, pos, state, Blocks.LARGE_AMETHYST_BUD)
            block == Blocks.LARGE_AMETHYST_BUD -> growBud(level, pos, state, Blocks.AMETHYST_CLUSTER)

            // 原木：替换成同方向的启迪原木。
            state.`is`(BlockTags.LOGS) -> {
                val axis = state.getValue(RotatedPillarBlock.AXIS)
                level.setBlockAndUpdate(
                    pos,
                    HexBlocks.EDIFIED_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis),
                )
            }

            // 石头类方块（#c:stone）：替换成板岩块。
            state.`is`(C_STONE) -> {
                level.setBlockAndUpdate(pos, HexBlocks.SLATE_BLOCK.defaultBlockState())
            }

            // 其他方块：什么都不做。
        }
    }

    /** 把紫水晶芽替换成下一阶段，保留朝向与含水状态。 */
    private fun growBud(level: ServerLevel, pos: BlockPos, state: BlockState, next: Block) {
        val facing = state.getValue(AmethystClusterBlock.FACING)
        val waterlogged = state.getValue(AmethystClusterBlock.WATERLOGGED)
        level.setBlockAndUpdate(
            pos,
            next.defaultBlockState()
                .setValue(AmethystClusterBlock.FACING, facing)
                .setValue(AmethystClusterBlock.WATERLOGGED, waterlogged),
        )
    }
}

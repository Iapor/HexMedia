package io.github.iapor.hexmedia.casting.actions.spells

import at.petrak.hexcasting.api.casting.ParticleSpray
import at.petrak.hexcasting.api.casting.RenderedSpell
import at.petrak.hexcasting.api.casting.castables.SpellAction
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.mishaps.Mishap
import at.petrak.hexcasting.api.casting.mishaps.MishapBadCaster
import at.petrak.hexcasting.api.casting.eval.env.PlayerBasedCastEnv
import at.petrak.hexcasting.api.misc.MediaConstants
import at.petrak.hexcasting.common.lib.HexBlocks
import at.petrak.hexcasting.common.lib.HexDamageTypes
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.registries.Registries
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.util.RandomSource
import net.minecraft.world.damagesource.DamageSource
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.AmethystClusterBlock
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.Vec3

/** 可以长在空位里的紫水晶芽和紫水晶簇（四个等级）。 */
private val AMETHYST_BUDS: List<Block> = listOf(
    Blocks.SMALL_AMETHYST_BUD,
    Blocks.MEDIUM_AMETHYST_BUD,
    Blocks.LARGE_AMETHYST_BUD,
    Blocks.AMETHYST_CLUSTER,
)

/**
 * 牺牲（sacrifice），卓越法术。
 *
 * 栈参数：无 -> 无
 * 限制：只能由真实玩家本体施放（法杖/术石这类 PlayerBasedCastEnv）；
 * 法术环之类的环境会抛出事故，假玩家（机械手/自动化造出来的非在线 ServerPlayer）则完全不产生效果。
 * 效果：
 * 1. 抽干施法者的全部媒质；不够的部分会按 HEX CASTING 的 overcast 规则从生命里扣，
 *    正常情况下施法者会当场死亡，死亡讯息是「%s的意识消散为了能量」。
 * 2. 万一施法者还活着（创造模式、无敌等），再用同一种 overcast 伤害补刀，
 *    保证死亡讯息一致。
 * 3. 在施法者眼睛的位置引发一场带火的爆炸，威力 = floor(以紫水晶粉计的媒质量 / 100)，限制在 1..50。
 * 4. 爆炸之后随机替换爆炸范围内的表面方块（至少有一面邻接空气或可替换方块），
 *    并按媒质量解锁方块种类：
 *    - 媒质量 > 100 份紫水晶粉：紫水晶块；
 *    - 媒质量 > 300 份：紫水晶母岩，并在空位里随机长出紫水晶芽/簇；
 *    - 媒质量 > 1000 份：淬灵晶块（hexcasting:quenched_allay）。
 */
object OpSacrifice : SpellAction {
    /** 没有参数。 */
    override val argc = 0

    /** 爆炸半径（格）大约是爆炸威力的 2 倍。 */
    private const val RADIUS_PER_POWER = 2.0

    /** 每份紫水晶粉大致能替换多少方块。 */
    private const val REPLACE_PER_DUST = 8L

    /** 替换方块数量的上下限。 */
    private const val MIN_REPLACEMENTS = 16L
    private const val MAX_REPLACEMENTS = 2048L

    /** 紫水晶芽/簇的数量上限。 */
    private const val MAX_BUDS = 512

    /** 以紫水晶粉计的媒质量达到这些值时，解锁对应的方块。 */
    private const val AMETHYST_THRESHOLD = 100
    private const val BUDDING_THRESHOLD = 300
    private const val QUENCHED_THRESHOLD = 1000

    override fun execute(args: List<Iota>, env: CastingEnvironment): SpellAction.Result {
        // 1. 取出施法者。注意：法术环（CircleCastEnv）也会给出一个 ServerPlayer，
        //    所以下面还要单独检查环境类型。
        val caster = env.castingEntity as? ServerPlayer ?: throw MishapBadCaster()

        // 2. 假玩家（自动化机械手、法术环等造出来的 ServerPlayer）不产生任何效果：
        //    不扣媒质、不致死、不爆炸、不换方块。
        if (isFakePlayer(caster)) return noOpResult()

        // 3. 只能由玩家本体施放：法杖、术石这类 PlayerBasedCastEnv 可以；
        //    法术环（CircleCastEnv）之类的环境一律拒绝，抛出事故。
        if (env !is PlayerBasedCastEnv) throw MishapBadCaster()

        // 模拟抽取一次「无限多」的媒质。extractMedia 返回的是「还没付清的差额」，
        // 所以实际总量 = Long.MAX_VALUE - 差额；模拟抽取会把 overcast（生命折算的媒质）也算进去。
        val remaining = env.extractMedia(Long.MAX_VALUE, true)
        val media = if (remaining <= 0L) Long.MAX_VALUE else Long.MAX_VALUE - remaining

        return SpellAction.Result(
            // 真正的献祭在世界里发生，留到 cast 里做。
            Spell(caster, media),
            // 媒质不通过 cost 扣除：我们要的是「全部」，数量在 cast 里手动抽干。
            0L,
            listOf(ParticleSpray.cloud(caster.getEyePosition(), 1.0)),
        )
    }

    /** 非真实玩家时的空结果：一个什么都不做的效果，也不消耗媒质。 */
    private fun noOpResult(): SpellAction.Result = SpellAction.Result(NoOp, 0L, emptyList())

    /** 什么都不做的法术效果。 */
    private object NoOp : RenderedSpell {
        override fun cast(env: CastingEnvironment) {
            // 故意什么都不做。
        }
    }

    /**
     * 真正的献祭效果。
     *
     * 注意：cast 里不要抛 mishap；所有会失败的检查都应该在 execute 里完成。
     */
    private data class Spell(val caster: ServerPlayer, val media: Long) : RenderedSpell {
        override fun cast(env: CastingEnvironment) {
            val level = env.world
            // 先记下眼睛的位置，后面爆炸要用。
            val eye = caster.getEyePosition()

            // 1. 抽干全部媒质。差额会按 overcast 规则变成对生命的伤害，通常当场死亡。
            env.extractMedia(media, false)

            // 2. 万一还活着（创造模式、无敌、对伤害免疫……），用同一种 overcast 伤害补刀。
            //    这样死亡讯息仍然是「%s的意识消散为了能量」，而不是普通的死亡讯息。
            //    注意：DamageSources#source(ResourceKey) 在 common 的映射里是私有的，
            //    所以这里用公开的 DamageSource(Holder) 构造一个同样的伤害源。
            if (caster.isAlive) {
                val overcast = DamageSource(
                    level.registryAccess()
                        .registryOrThrow(Registries.DAMAGE_TYPE)
                        .getHolderOrThrow(HexDamageTypes.OVERCAST),
                )
                Mishap.trulyHurt(caster, overcast, Float.MAX_VALUE)
            }

            // 3. 这次献祭的媒质量（以紫水晶粉计）。创造模式下模拟值会非常大，这里收进 Int。
            val dust = (media / MediaConstants.DUST_UNIT)
                .coerceIn(0L, Int.MAX_VALUE.toLong())
                .toInt()

            // 4. 在眼睛处引发带火爆炸：威力 = floor(dust / 100)，限制在 1..50。
            val power = (dust / 100).coerceIn(1, 50)
            level.explode(
                null,
                eye.x, eye.y, eye.z,
                power.toFloat(),
                true,
                Level.ExplosionInteraction.BLOCK,
            )

            // 5. 根据媒质量决定可以用来替换的方块。20 份以下什么都没有，只剩爆炸。
            val pool = ArrayList<BlockState>(3)
            if (dust > AMETHYST_THRESHOLD) pool.add(Blocks.AMETHYST_BLOCK.defaultBlockState())
            if (dust > BUDDING_THRESHOLD) pool.add(Blocks.BUDDING_AMETHYST.defaultBlockState())
            if (dust > QUENCHED_THRESHOLD) pool.add(HexBlocks.QUENCHED_ALLAY.defaultBlockState())
            if (pool.isEmpty()) return

            val random = level.random
            val radius = power * RADIUS_PER_POWER
            val targetCount = (dust * REPLACE_PER_DUST)
                .coerceIn(MIN_REPLACEMENTS, MAX_REPLACEMENTS)
                .toInt()

            // 在爆炸范围里随机取「表面方块」：从爆心向外发射线，第一块碰到的实心方块
            // 就是爆炸后的墙面（它一定至少有一面朝着爆炸空腔，也就是邻接空气）。
            val targets = LinkedHashSet<BlockPos>()
            var attempts = 0
            while (targets.size < targetCount && attempts < targetCount * 8) {
                attempts++
                val pos = findSurfaceBlock(level, random, eye, radius) ?: continue
                targets.add(pos)
            }

            for (pos in targets) {
                level.setBlock(pos, pool[random.nextInt(pool.size)], Block.UPDATE_ALL)
            }

            // 6. 媒质量 > 100 份时，在爆炸后的空位里再长出各级紫水晶芽/簇。
            //    它们必须贴在相邻的实心方块上，朝向背离支撑面（天花板上的朝下，墙上的朝外）。
            if (dust > BUDDING_THRESHOLD) {
                val budCount = (targets.size / 3).coerceAtMost(MAX_BUDS)
                var placed = 0
                for (pos in targets) {
                    if (placed >= budCount) break

                    // 在已替换的方块旁边找一个空气位置，把芽种在那里。
                    val directions = Direction.values()
                    var airDir: Direction? = null
                    for (i in 0 until 4) {
                        val dir = directions[random.nextInt(directions.size)]
                        if (level.getBlockState(pos.relative(dir)).isAir) {
                            airDir = dir
                            break
                        }
                    }
                    val dir = airDir ?: continue
                    val budPos = pos.relative(dir)

                    // 芽要“贴”在支撑方块上：FACING 是从支撑方块指向芽的方向
                    // （支撑在上方时朝下，支撑在墙上时朝外）。
                    val bud = AMETHYST_BUDS[random.nextInt(AMETHYST_BUDS.size)].defaultBlockState()
                        .setValue(AmethystClusterBlock.FACING, dir)
                    level.setBlock(budPos, bud, Block.UPDATE_ALL)
                    placed++
                }
            }
        }
    }
}

/**
 * 从 [center] 向随机方向射出一条线，返回第一块实心且暴露在空气中的方块。
 * 爆炸把中心附近挖空成空腔，所以从中心往外走，第一块实心方块就是爆炸后的墙面。
 * 如果在 [radius] 范围内什么都没找到（比如射线指向天空），返回 null。
 */
private fun findSurfaceBlock(
    level: ServerLevel,
    random: RandomSource,
    center: Vec3,
    radius: Double,
): BlockPos? {
    // 随机单位向量
    val theta = random.nextDouble() * Math.PI * 2.0
    val cosPhi = random.nextDouble() * 2.0 - 1.0
    val sinPhi = kotlin.math.sqrt(1.0 - cosPhi * cosPhi)
    val dx = sinPhi * kotlin.math.cos(theta)
    val dy = cosPhi
    val dz = sinPhi * kotlin.math.sin(theta)

    var r = 1.0
    while (r <= radius) {
        val pos = BlockPos.containing(
            center.x + dx * r,
            center.y + dy * r,
            center.z + dz * r,
        )
        if (level.isLoaded(pos)) {
            val state = level.getBlockState(pos)
            if (!state.isAir && hasExposedNeighbor(level, pos)) return pos
        }
        r += 1.0
    }
    return null
}

/** 这个方块是否至少有一面邻接空气或可替换方块（也就是爆炸后的「表面」方块）。 */
private fun hasExposedNeighbor(level: Level, pos: BlockPos): Boolean {
    for (dir in Direction.values()) {
        val neighbor = level.getBlockState(pos.relative(dir))
        if (neighbor.isAir || neighbor.canBeReplaced()) return true
    }
    return false
}

/**
 * 判断一个 [ServerPlayer] 是不是「假玩家」（机械手、自动化、法术环之类造出来的）。
 *
 * 两道判断：
 * 1. 没有网络连接：大多数假玩家根本没有 connection；
 * 2. 不在这台服务器的在线玩家列表里：有些模组会给假玩家塞一个假的 connection 来避免 NPE，
 *    但它们不会（也没法）把自己注册进 PlayerList，所以用 UUID 反查一定对不上。
 */
private fun isFakePlayer(player: ServerPlayer): Boolean {
    if (player.connection == null) return true
    val server = player.server ?: return true
    return server.playerList.getPlayer(player.uuid) !== player
}

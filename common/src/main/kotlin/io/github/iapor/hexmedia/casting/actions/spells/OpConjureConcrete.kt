package io.github.iapor.hexmedia.casting.actions.spells

import at.petrak.hexcasting.api.casting.ParticleSpray
import at.petrak.hexcasting.api.casting.RenderedSpell
import at.petrak.hexcasting.api.casting.castables.SpellAction
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.getIntBetween
import at.petrak.hexcasting.api.casting.getVec3
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.mishaps.MishapBadBlock
import at.petrak.hexcasting.api.misc.MediaConstants
import at.petrak.hexcasting.xplat.IXplatAbstractions
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.context.DirectionalPlaceContext
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.phys.Vec3

/**
 * 构筑混凝土（conjure_concrete）。
 *
 * 栈参数：vec, num -> （vec 是坐标，先入栈；num 是颜色序号，在栈顶）
 * 效果：在 vec 指向的方块位置凭空构筑一块给定颜色的混凝土。
 * 消耗：10 点媒质，也就是千分之一份紫水晶粉（[MediaConstants.DUST_UNIT] / 1000）。
 *
 * 生效条件（与 HEX CASTING 的「构筑方块」一致）：
 * 1. 目标位置必须在施法范围内，并且施法者对该位置有编辑权限；
 * 2. 目标位置上的方块必须是可以被直接替换的方块（空气、水、草、雪层等），
 *    判断方式和原版放置方块一样，使用 BlockState#canBeReplaced。
 *
 * 任何一条不满足都会抛出 mishap，法术不会消耗媒质。
 */
object OpConjureConcrete : SpellAction {
    /** 需要从栈上取两个参数：坐标和颜色序号。 */
    override val argc = 2

    /**
     * 颜色序号与混凝土方块的对应关系，序号从 0 开始。
     * 这个顺序就是帕秋莉手册里写的顺序，也是玩家实际传进来的数字含义，不要随意调整。
     * 译名使用游戏内官方中文（light_gray = 淡灰色、light_blue = 淡蓝色、pink = 粉红色）。
     *
     * 说明：这里存的是 [Block] 而不是 Item，因为我们是直接往世界里放方块，不经过物品。
     */
    private val CONCRETES: List<Block> = listOf(
        Blocks.WHITE_CONCRETE,      // 0：白色混凝土
        Blocks.LIGHT_GRAY_CONCRETE, // 1：淡灰色混凝土
        Blocks.GRAY_CONCRETE,       // 2：灰色混凝土
        Blocks.BLACK_CONCRETE,      // 3：黑色混凝土
        Blocks.BROWN_CONCRETE,      // 4：棕色混凝土
        Blocks.RED_CONCRETE,        // 5：红色混凝土
        Blocks.ORANGE_CONCRETE,     // 6：橙色混凝土
        Blocks.YELLOW_CONCRETE,     // 7：黄色混凝土
        Blocks.LIME_CONCRETE,       // 8：黄绿色混凝土
        Blocks.GREEN_CONCRETE,      // 9：绿色混凝土
        Blocks.CYAN_CONCRETE,       // 10：青色混凝土
        Blocks.LIGHT_BLUE_CONCRETE, // 11：淡蓝色混凝土
        Blocks.BLUE_CONCRETE,       // 12：蓝色混凝土
        Blocks.PURPLE_CONCRETE,     // 13：紫色混凝土
        Blocks.MAGENTA_CONCRETE,    // 14：品红色混凝土
        Blocks.PINK_CONCRETE,       // 15：粉红色混凝土
    )

    override fun execute(args: List<Iota>, env: CastingEnvironment): SpellAction.Result {
        // 第 0 个参数是坐标（vec）。BlockPos.containing 会把小数坐标换算成它所在的方块坐标，
        // 取整规则和 HEX CASTING 其他需要方块坐标的法术保持一致。
        val pos = BlockPos.containing(args.getVec3(0, argc))

        // 先检查施法范围：目标不在范围内、或者施法者没有权限修改这个位置时，
        // 这里会直接抛出 MishapBadLocation，法术到此为止。
        env.assertPosInRangeForEditing(pos)

        // 第 1 个参数是颜色序号（num）。
        // 这里用 getIntBetween 而不是 getInt：
        // - getInt 会把小数截断，而 getIntBetween 只接受 0..15 之间的整数（允许极小的浮点误差）；
        // - 传入越界或者不是整数的数字时，它会抛出 MishapInvalidIota（int.between），
        //   而不是让我们自己去数组越界。
        val color = args.getIntBetween(1, 0, CONCRETES.lastIndex, argc)
        val concrete = CONCRETES[color]

        // 复刻原版放置方块的判定：目标必须是「可被替换」的方块。
        // 这里用空的物品栈构造放置上下文，因为我们是凭空构筑，不消耗玩家手里的方块。
        // DirectionalPlaceContext(level, pos, 点击面, 物品, 玩家朝向) 是原版放置方块时常用的写法。
        val placeContext = DirectionalPlaceContext(
            env.world, pos,
            Direction.DOWN, ItemStack.EMPTY, Direction.UP,
        )
        if (!env.world.getBlockState(pos).canBeReplaced(placeContext)) {
            // 目标位置已经被别的方块占用了（比如石头、木板），
            // 用和「构筑方块」相同的 mishap 提示玩家这里放不下。
            throw MishapBadBlock.of(pos, "replaceable")
        }

        return SpellAction.Result(
            // 真正修改世界要等到法术结算时（[Spell.cast]）才做，
            // execute 里只负责检查参数并返回「要做的事」。
            Spell(pos, concrete),
            // 10 点媒质 = DUST_UNIT / 1000，即千分之一份紫水晶粉。
            MediaConstants.DUST_UNIT / 1000,
            // 在目标方块中心生成一团法术粒子，作为施法反馈。
            listOf(ParticleSpray.cloud(Vec3.atCenterOf(pos), 1.0)),
        )
    }

    /**
     * 真正的构筑效果。
     *
     * 注意：这个类里的 cast 方法不要抛 mishap！
     * 所有会失败的检查都必须在 execute 里做完，cast 里只做「尽力而为」的防御性检查，
     * 失败时直接 return 即可。
     */
    private data class Spell(val pos: BlockPos, val concrete: Block) : RenderedSpell {
        override fun cast(env: CastingEnvironment) {
            // 从 execute 到 cast 之间世界可能已经变化（例如别的玩家补上了方块），
            // 所以这里再检查一次编辑权限。
            if (!env.canEditBlockAt(pos)) return

            val world = env.world
            val placeContext = DirectionalPlaceContext(
                world, pos,
                Direction.DOWN, ItemStack.EMPTY, Direction.UP,
            )

            // 再检查一次目标是否仍然可以被替换，避免覆盖掉后来放上去的方块。
            if (!world.getBlockState(pos).canBeReplaced(placeContext)) return

            // 尊重领地、保护类模组的放置限制，和 HEX CASTING 的构筑方块行为一致。
            val stack = ItemStack(concrete)
            if (!IXplatAbstractions.INSTANCE.isPlacingAllowed(world, pos, stack, env.castingEntity as? Player)) return

            // flag = Block.UPDATE_ALL（3）等价于原版放置方块使用的
            // UPDATE_NEIGHBORS | UPDATE_CLIENTS，会正常通知周围方块并同步给客户端。
            world.setBlock(pos, concrete.defaultBlockState(), Block.UPDATE_ALL)
        }
    }
}

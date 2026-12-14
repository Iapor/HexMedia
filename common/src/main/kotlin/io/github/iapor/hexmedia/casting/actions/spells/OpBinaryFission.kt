package io.github.iapor.hexmedia.casting.actions.spells

import at.petrak.hexcasting.api.casting.ParticleSpray
import at.petrak.hexcasting.api.casting.RenderedSpell
import at.petrak.hexcasting.api.casting.castables.SpellAction
import at.petrak.hexcasting.api.casting.eval.CastingEnvironment
import at.petrak.hexcasting.api.casting.getMob
import at.petrak.hexcasting.api.casting.iota.Iota
import at.petrak.hexcasting.api.casting.mishaps.MishapBadEntity
import at.petrak.hexcasting.api.casting.mishaps.MishapImmuneEntity
import at.petrak.hexcasting.api.misc.MediaConstants
import at.petrak.hexcasting.api.utils.asTranslatedComponent
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.Mob

/**
 * 二分裂（binary_fission）。
 *
 * 栈参数：entity -> （一个生物）
 * 效果：用无来源的虚空伤害杀死这个生物，然后在原地生成两个**幼年**版本的同类生物。
 * 消耗：100000 点媒质，也就是 10 份紫水晶粉（[MediaConstants.DUST_UNIT] * 10）。
 *
 * 限制：
 * 1. 只接受 [Mob]（getMob 会拒绝玩家、物品、盔甲架等非生物实体）；
 * 2. 生物必须在施法范围内；
 * 3. 已经是幼年体的生物不能再次分裂，否则一对幼年体会无限增殖；
 * 4. 这个生物必须存在幼年形态，否则抛出事故，法术不会消耗媒质。
 */
object OpBinaryFission : SpellAction {
    /** 只需要一个参数：要分裂的生物。 */
    override val argc = 1

    override fun execute(args: List<Iota>, env: CastingEnvironment): SpellAction.Result {
        // getMob 只接受 Mob：玩家不是 Mob，所以「非玩家生物」这个要求由它自动保证，
        // 传入玩家或非生物实体会抛出 MishapInvalidIota。
        val target = args.getMob(0, argc)

        // 目标生物必须在施法范围内，否则抛出 MishapEntityTooFarAway。
        env.assertEntityInRange(target)

        // 已经死掉的生物没法再被杀一次，直接当作不能作用的生物处理。
        if (!target.isAlive) {
            throw MishapImmuneEntity(target)
        }

        // 幼年生物不能再分裂：否则两只幼年体又能各自分裂，很快就会刷爆世界。
        // 和「没有幼年形态」一样，这里在 execute 里抛出事故，所以不会扣除媒质。
        if (target.isBaby) {
            throw MishapBadEntity(target, "hexmedia.mishap.not_baby".asTranslatedComponent())
        }

        // 试探性地创建一个同类型的幼年体：如果这个类型根本没有幼年形态，
        // setBaby(true) 不会生效（isBaby 仍然是 false），createBaby 会返回 null。
        // 这一步只做检查，创建出来的实体不会进入世界。
        if (createBaby(target.type, env.world) == null) {
            // 没有幼年形态：抛出事故。因为是在 execute 里抛出，
            // 媒质还没被扣除，所以这次施法不消耗媒质。
            throw MishapBadEntity(target, "hexmedia.mishap.no_baby_form".asTranslatedComponent())
        }

        return SpellAction.Result(
            // 真正杀生物、生成幼年体要等到法术结算时（[Spell.cast]）才做。
            Spell(target),
            // 100000 点媒质 = 10 份紫水晶粉。
            MediaConstants.DUST_UNIT * 10,
            // 在生物身体中间放一团法术粒子。
            listOf(ParticleSpray.cloud(target.position().add(0.0, target.bbHeight / 2.0, 0.0), 1.0)),
        )
    }

    /**
     * 真正的分裂效果。
     *
     * 注意：cast 里不要抛 mishap；所有会失败的检查都应该在 execute 里完成，
     * 这里只做防御性的判断，失败时直接 return。
     */
    private data class Spell(val target: Mob) : RenderedSpell {
        override fun cast(env: CastingEnvironment) {
            if (!target.isAlive) return

            val level = env.world
            // 用「无来源」的虚空伤害杀死目标：fellOutOfWorld 就是原版掉出世界时使用的伤害类型，
            // 它没有攻击者（getEntity() 为 null），也无视护甲，和需求里的「无来源的虚空伤害」一致。
            // 伤害值给 Float.MAX_VALUE，保证一次就能把生物杀死。
            if (!target.hurt(level.damageSources().fellOutOfWorld(), Float.MAX_VALUE)) return

            // 如果因为某些原因没有死掉（例如对虚空伤害免疫的生物），就不要生成幼年体，
            // 避免出现「生物没死却多出两个」的情况。
            if (target.isAlive) return

            // 先创建好两个幼年体，再一起放进世界，避免只生成一只的情况。
            // type.create 生成的是全新的、没有任何 NBT 的实体：
            // 不会继承原生物的生命值、装备、自定义名字、药水效果等属性。
            val first = createBaby(target.type, level) ?: return
            val second = createBaby(target.type, level) ?: return

            for (baby in listOf(first, second)) {
                // 放在原生物所在的位置。这里只复制坐标，不复制朝向、属性或 NBT。
                baby.moveTo(target.x, target.y, target.z)
                level.addFreshEntity(baby)
            }
        }
    }
}

/**
 * 创建一个指定类型的幼年体；如果这个类型没有幼年形态则返回 null。
 *
 * 原理：Minecraft 里所有能「变成幼年体」的生物都重写了 [Mob.setBaby] 和
 * [net.minecraft.world.entity.LivingEntity.isBaby]（例如 [net.minecraft.world.entity.AgeableMob]、
 * 僵尸、猪灵、僵尸疣猪兽）。默认的 Mob.setBaby 什么都不做，isBaby 也一直是 false，
 * 所以调用 setBaby(true) 之后再读 isBaby 就能判断这个类型到底支不支持幼年形态。
 */
private fun createBaby(type: EntityType<*>, level: ServerLevel): Mob? {
    // 创建同类型实体；玩家之类无法创建的实体类型会返回 null。
    val baby = type.create(level) as? Mob ?: return null

    // 尝试把它设为幼年体。
    baby.setBaby(true)

    // 如果类型不支持幼年形态，isBaby 仍然是 false，返回 null 表示「没有幼年版本」。
    return if (baby.isBaby) baby else null
}

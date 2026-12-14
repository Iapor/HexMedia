package io.github.iapor.hexmedia.registry

import at.petrak.hexcasting.api.casting.ActionRegistryEntry
import at.petrak.hexcasting.api.casting.castables.Action
import at.petrak.hexcasting.api.casting.math.HexDir
import at.petrak.hexcasting.api.casting.math.HexPattern
import at.petrak.hexcasting.common.lib.HexRegistries
import at.petrak.hexcasting.common.lib.hex.HexActions
import io.github.iapor.hexmedia.casting.actions.spells.OpAllayToVex
import io.github.iapor.hexmedia.casting.actions.spells.OpBinaryFission
import io.github.iapor.hexmedia.casting.actions.spells.OpConjureConcrete
import io.github.iapor.hexmedia.casting.actions.spells.OpConjureMediaBarrier
import io.github.iapor.hexmedia.casting.actions.spells.OpConjureMediaCrystal
import io.github.iapor.hexmedia.casting.actions.spells.OpCrucio
import io.github.iapor.hexmedia.casting.actions.spells.OpPainExtraction
import io.github.iapor.hexmedia.casting.actions.spells.OpSacrifice
import io.github.iapor.hexmedia.casting.actions.spells.OpVexToAllay

object HexmediaActions : HexmediaRegistrar<ActionRegistryEntry>(
    HexRegistries.ACTION,
    { HexActions.REGISTRY },
) {
    // 构筑混凝土：vec, num ->，在给定坐标构筑给定颜色的混凝土。
    // 第二个参数是从 0 开始的颜色序号（0 白 … 15 粉红），对应关系见 OpConjureConcrete.CONCRETES。
    // 签名（笔顺）里的每个字母表示「画完当前这一笔之后笔尖要转多少」：
    // w 不转、e 右转 60°、d 右转 120°、s 掉头、a 左转 120°、q 左转 60°。
    // 这里从 EAST 方向起笔；HEX CASTING 只按角度序列匹配图案，所以起笔方向不影响图案的识别。
    val CONJURE_CONCRETE = make("conjure_concrete", HexDir.EAST, "wwqwwaqwedwaqwwqqwedwaqwwqqwedwaqww", OpConjureConcrete)

    // 二分裂：entity ->，用无来源的虚空伤害杀死一个生物并把它分裂成两个幼年体。
    // 该生物必须有幼年形态、且本身不是幼年体，否则施法会抛出事故且不消耗媒质；成功时消耗 10 份紫水晶粉。
    // 笔顺从 SOUTH_WEST（西南）起笔，这样图案看起来像一个十字架。
    val BINARY_FISSION = make("binary_fission", HexDir.SOUTH_WEST, "qwwaqawqewqaqweqwaqawwq", OpBinaryFission)

    // 发散思维：entity ->，把悦灵直接移除（不击杀），在原地生成两个带增益的恼鬼。
    // 成功时消耗 50 份紫水晶粉；传入的不是悦灵会抛出事故且不消耗媒质。
    val ALLAY_TO_VEX = make("allay_to_vex", HexDir.SOUTH_EAST, "waqawdeqewdwe", OpAllayToVex)

    // 整理思绪：entity ->，把恼鬼直接移除（不击杀），在原地生成一只悦灵。
    // 成功时消耗 50 份紫水晶粉；传入的不是恼鬼会抛出事故且不消耗媒质。
    val VEX_TO_ALLAY = make("vex_to_allay", HexDir.SOUTH_EAST, "waqawdeqedade", OpVexToAllay)

    // 牺牲：无参数，抽干施法者的全部媒质并致死，然后在眼睛处爆炸、把周围变成紫水晶。
    // 这是一个卓越法术（great spell），需要觉醒后才能施放，图案每个世界都会不同。
    // 笔顺从 NORTH_WEST（西北）起笔。
    val SACRIFICE = make("sacrifice", HexDir.NORTH_WEST, "wewdwewawwdewqqwdaddadwqqwedww", OpSacrifice)

    // 钻心剜骨：entity ->，给目标挂上 60 秒的钻心剜骨诅咒。
    // 卓越法术，起笔向东北。
    val CRUCIO = make("crucio", HexDir.NORTH_EAST, "wwwqweqwawwwqweqweaadadadadaeadqeadadaadaqdqeadqdadaddqeadqdadaqadadaeadqeada", OpCrucio)

    // 苦痛剥离：entity, vec3 ->，把濒死目标的痛苦注入方块。
    // 普通法术，起笔向西南。
    val PAIN_EXTRACTION = make("pain_extraction", HexDir.SOUTH_WEST, "eeeeedqewaadadadadaaw", OpPainExtraction)

    // 构筑媒质晶体：vec, num1, num2 ->，在指定位置生成媒质晶体。
    // 普通法术，起笔向西南。
    val CONJURE_MEDIA_CRYSTAL = make("conjure_media_crystal", HexDir.SOUTH_WEST, "eeewdwaqwadawq", OpConjureMediaCrystal)

    // 构筑媒质屏障：vec ->，在指定位置放置媒质屏障。
    // 普通法术，起笔向西南。
    val CONJURE_MEDIA_BARRIER = make("conjure_media_barrier", HexDir.SOUTH_WEST, "wewewewewewdwewedwwwdwwdwwwdewwwqadaqwqw", OpConjureMediaBarrier)

    private fun make(name: String, startDir: HexDir, signature: String, action: Action) =
        make(name, startDir, signature) { action }

    private fun make(name: String, startDir: HexDir, signature: String, getAction: () -> Action) = register(name) {
        ActionRegistryEntry(HexPattern.fromAngles(signature, startDir), getAction())
    }
}

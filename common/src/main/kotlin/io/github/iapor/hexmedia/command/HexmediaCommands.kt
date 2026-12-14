package io.github.iapor.hexmedia.command

import com.mojang.brigadier.arguments.IntegerArgumentType
import dev.architectury.event.events.common.CommandRegistrationEvent
import net.minecraft.ChatFormatting
import net.minecraft.commands.CommandSourceStack
import net.minecraft.commands.Commands
import net.minecraft.core.BlockPos
import net.minecraft.network.chat.Component
import net.minecraft.util.Mth

/** /hexmedia placedissociationstructure [x] [y] [z]（需要 OP）。 */
object HexmediaCommands {
    fun init() {
        CommandRegistrationEvent.EVENT.register { dispatcher, _, _ ->
            dispatcher.register(
                Commands.literal("hexmedia")
                    .requires { it.hasPermission(2) }
                    .then(
                        Commands.literal("placedissociationstructure")
                            // 不给坐标：以玩家眼部往下 5 格为中心
                            .executes { ctx ->
                                val source = ctx.source
                                val player = source.playerOrException
                                execute(
                                    source,
                                    BlockPos(
                                        Mth.floor(player.x),
                                        Mth.floor(player.eyeY) - 5,
                                        Mth.floor(player.z),
                                    ),
                                )
                            }
                            .then(
                                Commands.argument("x", IntegerArgumentType.integer())
                                    .then(
                                        Commands.argument("y", IntegerArgumentType.integer())
                                            .then(
                                                Commands.argument("z", IntegerArgumentType.integer())
                                                    .executes { ctx ->
                                                        execute(
                                                            ctx.source,
                                                            BlockPos(
                                                                IntegerArgumentType.getInteger(ctx, "x"),
                                                                IntegerArgumentType.getInteger(ctx, "y"),
                                                                IntegerArgumentType.getInteger(ctx, "z"),
                                                            ),
                                                        )
                                                    },
                                            ),
                                    ),
                            ),
                    ),
            )
        }
    }

    private fun execute(source: CommandSourceStack, center: BlockPos): Int {
        val player = source.player
        if (player != null) {
            val data = PlacementWarningData.get(source.server)
            if (!data.warned.contains(player.uuid)) {
                data.warned.add(player.uuid)
                data.setDirty()
                source.sendSystemMessage(
                    Component.translatable("hexmedia.command.placedissociationstructure.warning")
                        .withStyle(ChatFormatting.RED),
                )
                // 第一次只警告，不放置
                return 0
            }
        }

        return if (DissociationStructurePlacement.place(source.level, center)) 1 else 0
    }
}

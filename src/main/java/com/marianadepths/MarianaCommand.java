package com.marianadepths;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.marianadepths.world.DeepOceanChunkGenerator;
import com.marianadepths.world.OceanTerrain;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * /mariana enter   - travel to the Deep Ocean dimension (works in any world)
 * /mariana exit    - go back to the normal overworld spawn
 * /mariana trench  - teleport to the water above the nearest deep part of the Mariana Trench
 */
@Mod.EventBusSubscriber(modid = MarianaDepths.MOD_ID)
public final class MarianaCommand {
    public static final ResourceKey<Level> DEEP_OCEAN =
        ResourceKey.create(Registries.DIMENSION, new ResourceLocation(MarianaDepths.MOD_ID, "deep_ocean"));

    private MarianaCommand() {
    }

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("mariana")
            .requires(source -> source.hasPermission(2))
            .then(Commands.literal("enter").executes(MarianaCommand::enter))
            .then(Commands.literal("exit").executes(MarianaCommand::exit))
            .then(Commands.literal("trench").executes(MarianaCommand::trench)));
    }

    private static int enter(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayerOrException();
        ServerLevel target = source.getServer().getLevel(DEEP_OCEAN);
        if (target == null) {
            source.sendFailure(Component.translatable("msg.marianadepths.cmd.no_dimension"));
            return 0;
        }
        teleportToSurface(player, target, 0, 0);
        source.sendSuccess(() -> Component.translatable("msg.marianadepths.cmd.enter"), true);
        return 1;
    }

    private static int exit(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayerOrException();
        ServerLevel overworld = source.getServer().overworld();
        BlockPos spawn = overworld.getSharedSpawnPos();
        teleportToSurface(player, overworld, spawn.getX(), spawn.getZ());
        source.sendSuccess(() -> Component.translatable("msg.marianadepths.cmd.exit"), true);
        return 1;
    }

    private static int trench(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayerOrException();
        ServerLevel level = player.serverLevel();
        if (!(level.getChunkSource().getGenerator() instanceof DeepOceanChunkGenerator generator)) {
            source.sendFailure(Component.translatable("msg.marianadepths.cmd.not_deep"));
            return 0;
        }
        OceanTerrain terrain = generator.terrain(level.getChunkSource().randomState());
        int[] spot = terrain.findTrench(player.getBlockX(), player.getBlockZ(), 520, 12000);
        if (spot == null) {
            source.sendFailure(Component.translatable("msg.marianadepths.cmd.no_trench"));
            return 0;
        }
        player.teleportTo(level, spot[0] + 0.5, OceanTerrain.SEA_LEVEL + 1.0, spot[1] + 0.5,
            player.getYRot(), player.getXRot());
        source.sendSuccess(() -> Component.translatable("msg.marianadepths.cmd.trench", spot[0], spot[1]), true);
        return 1;
    }

    private static void teleportToSurface(ServerPlayer player, ServerLevel level, int x, int z) {
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        player.teleportTo(level, x + 0.5, y, z + 0.5, player.getYRot(), player.getXRot());
    }
}

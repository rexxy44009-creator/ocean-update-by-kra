package com.marianadepths;

import com.marianadepths.registry.ModEffects;
import com.marianadepths.world.DeepOceanChunkGenerator;
import com.marianadepths.world.OceanTerrain;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.LogicalSide;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Once a second, for every player in a Deep Ocean world:
 * <ul>
 *   <li>announces the Mariana Trench Zone when you swim down into it,</li>
 *   <li>applies the Deep Sea Pressure effect and its damage while you are underwater and deep enough.</li>
 * </ul>
 * Air pockets are safe: pressure only applies while your eyes are in water.
 */
@Mod.EventBusSubscriber(modid = MarianaDepths.MOD_ID)
public final class PressureHandler {
    public static final ResourceKey<DamageType> PRESSURE_DAMAGE =
        ResourceKey.create(Registries.DAMAGE_TYPE, new ResourceLocation(MarianaDepths.MOD_ID, "pressure"));

    private static final String[] ROMAN = {"I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};
    private static final Set<UUID> IN_TRENCH = ConcurrentHashMap.newKeySet();

    private PressureHandler() {
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.side != LogicalSide.SERVER) {
            return;
        }
        if (!(event.player instanceof ServerPlayer player) || player.tickCount % 20 != 0) {
            return;
        }
        if (!(player.level() instanceof ServerLevel level)
            || !(level.getChunkSource().getGenerator() instanceof DeepOceanChunkGenerator generator)) {
            IN_TRENCH.remove(player.getUUID());
            if (player.hasEffect(ModEffects.PRESSURE.get())) {
                player.removeEffect(ModEffects.PRESSURE.get());
            }
            return;
        }

        OceanTerrain terrain = generator.terrain(level.getChunkSource().randomState());
        double depth = OceanTerrain.SEA_LEVEL - player.getEyeY();
        int depthBlocks = Math.max(0, (int) Math.round(depth));

        // ---- Mariana Trench Zone
        boolean wasInside = IN_TRENCH.contains(player.getUUID());
        int columnDepth = terrain.waterDepth(player.getBlockX(), player.getBlockZ());
        boolean inside = wasInside
            ? columnDepth >= 120 && depth >= 100
            : columnDepth >= OceanTerrain.TRENCH_COLUMN_DEPTH && depth >= 120;
        if (inside && !wasInside) {
            IN_TRENCH.add(player.getUUID());
            announceTrench(player);
        } else if (!inside && wasInside) {
            IN_TRENCH.remove(player.getUUID());
            player.displayClientMessage(
                Component.translatable("msg.marianadepths.trench.leave").withStyle(ChatFormatting.GRAY), true);
        }

        // ---- pressure
        boolean pressured = Config.PRESSURE_ENABLED.get()
            && !player.isCreative()
            && !player.isSpectator()
            && player.isEyeInFluid(FluidTags.WATER)
            && depth >= Config.PRESSURE_START_DEPTH.get();

        if (!pressured) {
            if (player.hasEffect(ModEffects.PRESSURE.get())) {
                player.removeEffect(ModEffects.PRESSURE.get());
            }
            if (inside && Config.SHOW_DEPTH_READOUT.get()) {
                player.displayClientMessage(
                    Component.translatable("msg.marianadepths.readout.trench", depthBlocks, "-")
                        .withStyle(ChatFormatting.DARK_AQUA), true);
            }
            return;
        }

        int tier = Mth.clamp((int) ((depth - Config.PRESSURE_START_DEPTH.get()) / Config.BLOCKS_PER_LEVEL.get()), 0, 9);
        float damage = (float) (Config.BASE_DAMAGE.get() + tier * Config.DAMAGE_PER_LEVEL.get());

        player.addEffect(new MobEffectInstance(ModEffects.PRESSURE.get(), 50, tier, false, false, true));
        player.hurt(pressureSource(level), damage);

        if (Config.SHOW_DEPTH_READOUT.get()) {
            String key = inside ? "msg.marianadepths.readout.trench" : "msg.marianadepths.readout";
            player.displayClientMessage(
                Component.translatable(key, depthBlocks, ROMAN[tier])
                    .withStyle(tier >= 6 ? ChatFormatting.RED : tier >= 3 ? ChatFormatting.GOLD : ChatFormatting.AQUA),
                true);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        IN_TRENCH.remove(event.getEntity().getUUID());
    }

    private static DamageSource pressureSource(ServerLevel level) {
        return new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(PRESSURE_DAMAGE));
    }

    private static void announceTrench(ServerPlayer player) {
        player.connection.send(new ClientboundSetTitlesAnimationPacket(10, 80, 30));
        player.connection.send(new ClientboundSetSubtitleTextPacket(
            Component.translatable("msg.marianadepths.trench.subtitle").withStyle(ChatFormatting.GRAY)));
        player.connection.send(new ClientboundSetTitleTextPacket(
            Component.translatable("msg.marianadepths.trench.title").withStyle(ChatFormatting.DARK_AQUA, ChatFormatting.BOLD)));
        SoundEvent sound = ForgeRegistries.SOUND_EVENTS.getValue(new ResourceLocation("minecraft", "ambient.cave"));
        if (sound != null) {
            player.playNotifySound(sound, SoundSource.AMBIENT, 1.0F, 0.6F);
        }
    }
}

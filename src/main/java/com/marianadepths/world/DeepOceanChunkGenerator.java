package com.marianadepths.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.marianadepths.world.OceanTerrain.Column;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.Noises;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.RandomSupport;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.synth.NormalNoise;

/**
 * Chunk generator for the Deep Ocean world: a very tall world (Y -576 to 320) that is almost
 * entirely ocean, about 100 blocks deep, cut by the Mariana Trench (500-600 blocks deep).
 *
 * All the shape maths lives in {@link OceanTerrain}; this class only turns that into blocks.
 */
public class DeepOceanChunkGenerator extends ChunkGenerator {
    public static final Codec<DeepOceanChunkGenerator> CODEC = RecordCodecBuilder.create(instance ->
        instance.group(
            BiomeSource.CODEC.fieldOf("biome_source").forGetter(DeepOceanChunkGenerator::getBiomeSource)
        ).apply(instance, instance.stable(DeepOceanChunkGenerator::new)));

    private static final BlockState STONE = Blocks.STONE.defaultBlockState();
    private static final BlockState DEEPSLATE = Blocks.DEEPSLATE.defaultBlockState();
    private static final BlockState BEDROCK = Blocks.BEDROCK.defaultBlockState();
    private static final BlockState WATER = Blocks.WATER.defaultBlockState();
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();

    public DeepOceanChunkGenerator(BiomeSource biomeSource) {
        super(biomeSource);
    }

    @Override
    protected Codec<? extends ChunkGenerator> codec() {
        return CODEC;
    }

    // ------------------------------------------------------------------ terrain access

    /**
     * Terrain for this world. The world seed is not handed to chunk generators directly, so a
     * stable 64-bit value is derived from two of the world's seeded noise fields instead.
     */
    public OceanTerrain terrain(RandomState randomState) {
        NormalNoise a = randomState.getOrCreateNoise(Noises.CONTINENTALNESS);
        NormalNoise b = randomState.getOrCreateNoise(Noises.EROSION);
        long x = Double.doubleToLongBits(a.getValue(1013.37, 17.5, -4421.9));
        long y = Double.doubleToLongBits(b.getValue(-77.1, 3.3, 905.2));
        long seed = (x * 0x9E3779B97F4A7C15L) ^ Long.rotateLeft(y, 31);
        return OceanTerrain.forSeed(seed);
    }

    // ------------------------------------------------------------------ ChunkGenerator

    @Override
    public void applyCarvers(WorldGenRegion region, long seed, RandomState randomState, BiomeManager biomeManager,
                             StructureManager structureManager, ChunkAccess chunk, GenerationStep.Carving step) {
        // no caves or ravines: the whole world is already carved out by the ocean
    }

    @Override
    public void buildSurface(WorldGenRegion region, StructureManager structureManager, RandomState randomState, ChunkAccess chunk) {
        // surface layers are written together with the terrain in fillFromNoise
    }

    @Override
    public void spawnOriginalMobs(WorldGenRegion region) {
        ChunkPos chunkPos = region.getCenter();
        Holder<Biome> biome = region.getBiome(chunkPos.getWorldPosition().atY(region.getMaxBuildHeight() - 1));
        WorldgenRandom random = new WorldgenRandom(new LegacyRandomSource(RandomSupport.generateUniqueSeed()));
        random.setDecorationSeed(region.getSeed(), chunkPos.getMinBlockX(), chunkPos.getMinBlockZ());
        NaturalSpawner.spawnMobsForChunkGeneration(region, biome, chunkPos, random);
    }

    @Override
    public int getGenDepth() {
        return OceanTerrain.HEIGHT;
    }

    @Override
    public int getSeaLevel() {
        return OceanTerrain.SEA_LEVEL;
    }

    @Override
    public int getMinY() {
        return OceanTerrain.MIN_Y;
    }

    @Override
    public CompletableFuture<ChunkAccess> fillFromNoise(Executor executor, Blender blender, RandomState randomState,
                                                         StructureManager structureManager, ChunkAccess chunk) {
        OceanTerrain terrain = terrain(randomState);
        return CompletableFuture.supplyAsync(() -> {
            fill(terrain, chunk);
            return chunk;
        }, Util.backgroundExecutor());
    }

    @Override
    public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor level, RandomState randomState) {
        int top = terrain(randomState).sample(x, z).top;
        boolean waterCounts = type == Heightmap.Types.WORLD_SURFACE_WG
            || type == Heightmap.Types.WORLD_SURFACE
            || type == Heightmap.Types.MOTION_BLOCKING
            || type == Heightmap.Types.MOTION_BLOCKING_NO_LEAVES;
        int highest = waterCounts ? Math.max(top, OceanTerrain.WATER_TOP) : top;
        return Math.min(highest + 1, level.getMaxBuildHeight());
    }

    @Override
    public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState randomState) {
        int top = terrain(randomState).sample(x, z).top;
        int minY = level.getMinBuildHeight();
        BlockState[] states = new BlockState[level.getHeight()];
        for (int i = 0; i < states.length; i++) {
            int y = minY + i;
            if (y <= top) {
                states[i] = STONE;
            } else if (y <= OceanTerrain.WATER_TOP) {
                states[i] = WATER;
            } else {
                states[i] = AIR;
            }
        }
        return new NoiseColumn(minY, states);
    }

    @Override
    public void addDebugScreenInfo(List<String> info, RandomState randomState, BlockPos pos) {
        Column column = terrain(randomState).sample(pos.getX(), pos.getZ());
        info.add("Mariana: water depth " + column.waterDepth() + ", trench " + Math.round(column.trench * 100) + "%");
    }

    // ------------------------------------------------------------------ block placement

    private void fill(OceanTerrain terrain, ChunkAccess chunk) {
        ChunkPos chunkPos = chunk.getPos();
        int minX = chunkPos.getMinBlockX();
        int minZ = chunkPos.getMinBlockZ();

        Column[][] columns = new Column[16][16];
        int highestFill = OceanTerrain.WATER_TOP;
        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                Column c = terrain.sample(minX + lx, minZ + lz);
                columns[lx][lz] = c;
                highestFill = Math.max(highestFill, c.top);
            }
        }

        Heightmap oceanFloor = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
        Heightmap worldSurface = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);

        for (int index = 0; index < chunk.getSectionsCount(); index++) {
            int sectionMinY = chunk.getSectionYFromSectionIndex(index) << 4;
            if (sectionMinY > highestFill) {
                break;
            }
            LevelChunkSection section = chunk.getSection(index);
            for (int lx = 0; lx < 16; lx++) {
                for (int lz = 0; lz < 16; lz++) {
                    Column column = columns[lx][lz];
                    for (int ly = 0; ly < 16; ly++) {
                        int y = sectionMinY + ly;
                        BlockState state = blockAt(terrain, column, minX + lx, y, minZ + lz);
                        if (state != AIR) {
                            section.setBlockState(lx, ly, lz, state, false);
                        }
                    }
                }
            }
        }

        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                Column column = columns[lx][lz];
                oceanFloor.update(lx, column.top, lz, STONE);
                int surfaceY = Math.max(column.top, OceanTerrain.WATER_TOP);
                worldSurface.update(lx, surfaceY, lz, surfaceY == column.top ? STONE : WATER);
            }
        }

        placeTrees(terrain, chunk, columns);
    }

    private BlockState blockAt(OceanTerrain terrain, Column column, int x, int y, int z) {
        int top = column.top;
        if (y > top) {
            return y <= OceanTerrain.WATER_TOP ? WATER : AIR;
        }
        // bedrock floor, ragged over the bottom five layers like vanilla
        int bedrockHeight = y - OceanTerrain.MIN_Y;
        if (bedrockHeight == 0) {
            return BEDROCK;
        }
        if (bedrockHeight < 5 && terrain.hash01(x, y, z) < (5 - bedrockHeight) / 5.0) {
            return BEDROCK;
        }
        // surface skin
        int depthBelowTop = top - y;
        switch (column.surface) {
            case SAND -> {
                if (depthBelowTop < 4) return Blocks.SAND.defaultBlockState();
            }
            case GRAVEL -> {
                if (depthBelowTop < 3) return Blocks.GRAVEL.defaultBlockState();
            }
            case CLAY -> {
                if (depthBelowTop < 2) return Blocks.CLAY.defaultBlockState();
                if (depthBelowTop < 4) return Blocks.SAND.defaultBlockState();
            }
            case GRASS -> {
                if (depthBelowTop == 0) return Blocks.GRASS_BLOCK.defaultBlockState();
                if (depthBelowTop < 4) return Blocks.DIRT.defaultBlockState();
            }
            case TUFF -> {
                if (depthBelowTop < 3) return Blocks.TUFF.defaultBlockState();
            }
            case BASALT -> {
                if (depthBelowTop < 3) return Blocks.BASALT.defaultBlockState();
            }
            case MAGMA -> {
                if (depthBelowTop == 0) return Blocks.MAGMA_BLOCK.defaultBlockState();
                if (depthBelowTop < 3) return Blocks.BASALT.defaultBlockState();
            }
            case DEEPSLATE -> {
                if (depthBelowTop < 3) return DEEPSLATE;
            }
        }
        // bulk rock: stone above Y=0, deepslate below -8, mixed in between (same as vanilla)
        if (y >= 0) {
            return STONE;
        }
        if (y <= -8) {
            return DEEPSLATE;
        }
        return terrain.hash01(x, y, z) < (y + 8) / 8.0 ? STONE : DEEPSLATE;
    }

    /** A handful of oak trees on grassy islands so the spawn island has wood. */
    private void placeTrees(OceanTerrain terrain, ChunkAccess chunk, Column[][] columns) {
        ChunkPos chunkPos = chunk.getPos();
        RandomSource random = RandomSource.create(
            (long) (terrain.hash01(chunkPos.x, 7, chunkPos.z) * Long.MAX_VALUE));
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        BlockState log = Blocks.OAK_LOG.defaultBlockState();
        BlockState leaves = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);

        for (int attempt = 0; attempt < 5; attempt++) {
            int lx = 3 + random.nextInt(10);
            int lz = 3 + random.nextInt(10);
            Column column = columns[lx][lz];
            if (column.surface != OceanTerrain.Surface.GRASS || column.top < OceanTerrain.SEA_LEVEL + 3) {
                continue;
            }
            if (random.nextInt(3) != 0) {
                continue;
            }
            int x = chunkPos.getMinBlockX() + lx;
            int z = chunkPos.getMinBlockZ() + lz;
            int height = 4 + random.nextInt(3);
            int baseY = column.top + 1;

            for (int dy = height - 3; dy <= height; dy++) {
                int radius = dy >= height - 1 ? 1 : 2;
                for (int dx = -radius; dx <= radius; dx++) {
                    for (int dz = -radius; dz <= radius; dz++) {
                        if (radius == 2 && Math.abs(dx) == 2 && Math.abs(dz) == 2 && random.nextBoolean()) {
                            continue;
                        }
                        chunk.setBlockState(pos.set(x + dx, baseY + dy, z + dz), leaves, false);
                    }
                }
            }
            for (int dy = 0; dy < height; dy++) {
                chunk.setBlockState(pos.set(x, baseY + dy, z), log, false);
            }
        }
    }
}

package com.yan.herobrian.spawn;

import com.mojang.serialization.Codec;
import com.yan.herobrian.HerobrianMod;
import com.yan.herobrian.devtools.Debug;
import com.yan.herobrian.registry.ModEntities;
import com.yan.herobrian.settings.Settings;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.*;

import java.util.ArrayList;
import java.util.List;

public final class HerobrianSpawner {

    private static final int CHECK_INTERVAL = 40;

    public static final TagKey<Structure> ABANDONED = TagKey.create(
            Registries.STRUCTURE,
            Identifier.fromNamespaceAndPath(HerobrianMod.MOD_ID, "abandoned"));

    public static final AttachmentType<List<Long>> SPAWNED = AttachmentRegistry.createPersistent(
            Identifier.fromNamespaceAndPath(HerobrianMod.MOD_ID, "spawned_structures"),
            Codec.LONG.listOf());

    private HerobrianSpawner() {}

    public static void register() {
        ServerTickEvents.END_LEVEL_TICK.register(HerobrianSpawner::onWorldTick);
    }

    private static void onWorldTick(ServerLevel level) {
        if (level.getGameTime() % CHECK_INTERVAL != 0) return;

        for (ServerPlayer player : level.players()) {
            check(level, player);
        }
    }

    private static void check(ServerLevel level, ServerPlayer player) {
        StructureStart start = level.structureManager()
                .getStructureWithPieceAt(player.blockPosition(), ABANDONED);
        if (!start.isValid()) return;

        Identifier structureId = level.registryAccess()
                .lookupOrThrow(Registries.STRUCTURE)
                .getKey(start.getStructure());

        BoundingBox box = start.getBoundingBox();
        BlockPos center = box.getCenter();
        Identifier biomeId = biomeAt(level, center);

        if (!allowed(structureId, biomeId, start)) return;

        long key = BlockPos.asLong(box.minX(), 0, box.minZ());

        List<Long> done = level.getAttachedOrElse(SPAWNED, List.of());
        if (done.contains(key)) return;

        List<Long> updated = new ArrayList<>(done);
        updated.add(key);
        level.setAttached(SPAWNED, updated);

        BlockPos spawnPos = level.getFluidState(center).isEmpty()
                ? level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, center)
                : center;

        var herobrian = ModEntities.HEROBRIAN.spawn(level, spawnPos, EntitySpawnReason.STRUCTURE);
        if (herobrian == null) {
            Debug.LogWarning(String.format("Herobrian spawn FAILED at %s in %s",
                    spawnPos.toShortString(), level.dimension()));
            return;
        }
        herobrian.setPersistenceRequired();

        Debug.Log(String.format(
                "Herobrian spawned | structure=%s | biome=%s | dimension=%s | box=[%d,%d,%d -> %d,%d,%d] | spawn=[%d,%d,%d] | triggeredBy=%s",
                structureId, biomeId, level.dimension(),
                box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ(),
                spawnPos.getX(), spawnPos.getY(), spawnPos.getZ(),
                player.getName().getString()));
    }

    private static Identifier biomeAt(ServerLevel level, BlockPos pos) {
        return level.registryAccess()
                .lookupOrThrow(Registries.BIOME)
                .getKey(level.getBiome(pos).value());
    }

    private static boolean allowed(Identifier structureId, Identifier biomeId, StructureStart start) {
        if (structureId == null || biomeId == null) return false;
        if (!Settings.isStructureEnabled(structureId.toString())) return false;
        if (structureId.getPath().startsWith("village_") && !hasZombiePiece(start)) return false;
        return Settings.isBiomeEnabled(biomeId.toString());
    }

    private static boolean hasZombiePiece(StructureStart start) {
        for (StructurePiece piece : start.getPieces()) {
            if (piece instanceof PoolElementStructurePiece pool
                    && pool.getElement().toString().contains("/zombie/")) return true;
        }
        return false;
    }
}
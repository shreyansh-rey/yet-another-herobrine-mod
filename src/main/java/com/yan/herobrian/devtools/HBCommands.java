package com.yan.herobrian.devtools;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.yan.herobrian.entity.HerobrianEntity;
import com.yan.herobrian.registry.ModEntities;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class HBCommands {

    private record Kit(Item item, int count) {}

    private static final int MAX_SPAWN = 20;
    private static final double SPAWN_RING = 4.0;

    private static final List<Kit> GODKIT = List.of(
            new Kit(Items.NETHERITE_SWORD, 1),
            new Kit(Items.NETHERITE_AXE, 1),
            new Kit(Items.MACE, 1),
            new Kit(Items.NETHERITE_SPEAR, 1),
            new Kit(Items.TRIDENT, 1),
            new Kit(Items.SHIELD, 1),
            new Kit(Items.BOW, 1),
            new Kit(Items.CROSSBOW, 1),

            new Kit(Items.NETHERITE_HELMET, 1),
            new Kit(Items.NETHERITE_CHESTPLATE, 1),
            new Kit(Items.NETHERITE_LEGGINGS, 1),
            new Kit(Items.NETHERITE_BOOTS, 1),
            new Kit(Items.ELYTRA, 1),

            new Kit(Items.ARROW, 1),
            new Kit(Items.SPECTRAL_ARROW, 1),
            new Kit(Items.TIPPED_ARROW, 1),

            new Kit(Items.FISHING_ROD, 1),
            new Kit(Items.FIREWORK_ROCKET, 64),
            new Kit(Items.ENDER_PEARL, 16),
            new Kit(Items.ENCHANTED_GOLDEN_APPLE, 16),

            new Kit(Items.TNT, 64),
            new Kit(Items.WIND_CHARGE, 64)
    );

    private HBCommands() {}

    public static ItemStack godItem(Item item, int count, HolderLookup.Provider registries) {
        HolderLookup.RegistryLookup<Enchantment> lookup = registries.lookupOrThrow(Registries.ENCHANTMENT);
        List<Holder.Reference<Enchantment>> enchants = usableEnchants(lookup);

        ItemStack stack = new ItemStack(item, count);
        for (Holder.Reference<Enchantment> enchant : enchants) {
            if (enchant.value().canEnchant(stack)) {
                stack.enchant(enchant, enchant.value().getMaxLevel());
            }
        }

        if (item == Items.SHIELD) {
            forceEnchant(stack, lookup, Enchantments.THORNS, 3);
            forceEnchant(stack, lookup, Enchantments.KNOCKBACK, 2);
        }
        return stack;
    }

    public static ItemStack protArmor(Item item, HolderLookup.Provider registries) {
        HolderLookup.RegistryLookup<Enchantment> lookup = registries.lookupOrThrow(Registries.ENCHANTMENT);
        ItemStack stack = new ItemStack(item, 1);
        forceEnchant(stack, lookup, Enchantments.PROTECTION, 4);
        return stack;
    }

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                registerCommands(dispatcher));
    }

    public static ItemStack enchanted(Item item, int count, HolderLookup.Provider registries,
                                      Map<ResourceKey<Enchantment>, Integer> enchants) {
        HolderLookup.RegistryLookup<Enchantment> lookup = registries.lookupOrThrow(Registries.ENCHANTMENT);
        ItemStack stack = new ItemStack(item, count);
        enchants.forEach((key, level) -> forceEnchant(stack, lookup, key, level));
        return stack;
    }

    private static void registerCommands(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("herobrian")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("give")
                        .then(Commands.literal("godkit")
                                .executes(ctx -> giveGodKit(ctx.getSource()))))
                .then(Commands.literal("kill")
                        .then(Commands.literal("all")
                                .executes(ctx -> killAll(ctx.getSource()))))
                .then(Commands.literal("spawn")
                        .then(Commands.argument("n", IntegerArgumentType.integer(1, MAX_SPAWN))
                                .executes(ctx -> spawn(ctx.getSource(),
                                        IntegerArgumentType.getInteger(ctx, "n"))))));
    }

    private static int giveGodKit(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();

        int given = 0;
        for (Kit kit : GODKIT) {
            ItemStack stack = godItem(kit.item(), kit.count(), player.level().registryAccess());
            if (!player.getInventory().add(stack)) {
                player.drop(stack, false);
            }
            given++;
        }

        Debug.Log(String.format("godkit given | player=%s | entries=%d",
                player.getName().getString(), given));
        int count = given;
        source.sendSuccess(() -> Component.literal("God kit given: " + count + " entries"), false);
        return given;
    }

    private static int killAll(CommandSourceStack source) {
        MinecraftServer server = source.getServer();
        int killed = 0;

        for (ServerLevel level : server.getAllLevels()) {
            List<HerobrianEntity> found = new ArrayList<>();
            for (Entity e : level.getAllEntities()) {
                if (e instanceof HerobrianEntity h) found.add(h);
            }
            for (HerobrianEntity h : found) {
                h.remove(Entity.RemovalReason.KILLED);
                killed++;
            }
        }

        Debug.Log(String.format("herobrian kill all | removed=%d", killed));
        int count = killed;
        source.sendSuccess(() -> Component.literal("Removed " + count + " Herobrian"), false);
        return killed;
    }

    private static int spawn(CommandSourceStack source, int n) {
        ServerLevel level = source.getLevel();
        Vec3 origin = source.getPosition();
        int spawned = 0;

        for (int i = 0; i < n; i++) {
            double a = (Math.PI * 2.0) * i / n;
            int x = Mth.floor(origin.x + Math.cos(a) * SPAWN_RING);
            int z = Mth.floor(origin.z + Math.sin(a) * SPAWN_RING);
            BlockPos pos = level.getHeightmapPos(
                    Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z));

            HerobrianEntity h = ModEntities.HEROBRIAN.spawn(level, pos, EntitySpawnReason.STRUCTURE);
            if (h == null) continue;
            h.setPersistenceRequired();
            spawned++;
        }

        Debug.Log(String.format("herobrian spawn | requested=%d | spawned=%d | at=%s",
                n, spawned, origin));
        int count = spawned;
        source.sendSuccess(() -> Component.literal("Spawned " + count + " Herobrian"), false);
        return spawned;
    }

    private static List<Holder.Reference<Enchantment>> usableEnchants(HolderLookup.RegistryLookup<Enchantment> lookup) {
        return lookup.listElements()
                .filter(e -> !e.is(Enchantments.BINDING_CURSE) && !e.is(Enchantments.VANISHING_CURSE))
                .toList();
    }

    private static void forceEnchant(ItemStack stack, HolderLookup.RegistryLookup<Enchantment> lookup,
                                     ResourceKey<Enchantment> key, int level) {
        lookup.get(key).ifPresent(holder -> stack.enchant(holder, level));
    }
}
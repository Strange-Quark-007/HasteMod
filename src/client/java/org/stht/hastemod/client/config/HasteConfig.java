package org.stht.hastemod.client.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import org.stht.hastemod.HasteMod;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Environment(EnvType.CLIENT)
public class HasteConfig {
    public enum Shape {
        CUBE,
        SPHERE,
        LAYER,
        TUNNEL
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG_PATH = FabricLoader.getInstance().getConfigDir().resolve(HasteMod.MOD_ID + ".json");

    private static HasteConfig instance;

    public Shape shape = Shape.CUBE;
    public int radius = 4;
    public int blocksPerTick = 16;
    public int tickDelay = 2;
    public List<String> ignoredBlocks = new ArrayList<>();

    private transient Set<String> ignoredBlockIds = Set.of();
    private transient Set<Item> ignoredItems = Set.of();

    public static HasteConfig get() {
        if (instance == null) instance = load();
        return instance;
    }

    private static HasteConfig load() {
        try {
            if (Files.exists(CONFIG_PATH)) {
                String json = Files.readString(CONFIG_PATH);
                HasteConfig loaded = GSON.fromJson(json, HasteConfig.class);
                if (loaded != null) return loaded.sanitized();
            }
        } catch (IOException | RuntimeException e) {
            HasteMod.LOGGER.error("Failed to load config", e);
        }
        HasteConfig fresh = new HasteConfig();
        fresh.save();
        return fresh;
    }

    public void save() {
        sanitized();
        try {
            Files.createDirectories(CONFIG_PATH.getParent());
            Files.writeString(CONFIG_PATH, GSON.toJson(this));
        } catch (IOException e) {
            HasteMod.LOGGER.error("Failed to save config", e);
        }
    }

    public boolean isBlockIgnored(Block block) {
        if (ignoredBlockIds.isEmpty() && ignoredItems.isEmpty()) return false;
        String id = BuiltInRegistries.BLOCK.getKey(block).toString();
        if (ignoredBlockIds.contains(id)) return true;
        Item item = block.asItem();
        return item != Items.AIR && ignoredItems.contains(item);
    }

    public boolean addIgnoredBlock(Block block) {
        if (isBlockIgnored(block)) return false;
        ignoredBlocks.add(BuiltInRegistries.BLOCK.getKey(block).toString());
        save();
        return true;
    }

    private void refreshIgnoredCache() {
        Set<String> normalized = new HashSet<>();
        Set<Item> items = new HashSet<>();
        for (String entry : ignoredBlocks) {
            if (entry == null) continue;
            String trimmed = entry.trim().toLowerCase(Locale.ROOT);
            if (trimmed.isEmpty()) continue;
            String fullId = trimmed.contains(":") ? trimmed : "minecraft:" + trimmed;
            normalized.add(fullId);

            Identifier parsed = Identifier.tryParse(fullId);
            if (parsed != null && BuiltInRegistries.BLOCK.containsKey(parsed)) {
                Item item = BuiltInRegistries.BLOCK.getValue(parsed).asItem();
                if (item != Items.AIR) {
                    items.add(item);
                }
            }
        }
        this.ignoredBlockIds = Set.copyOf(normalized);
        this.ignoredItems = Set.copyOf(items);
    }

    private HasteConfig sanitized() {
        if (shape == null) shape = Shape.CUBE;
        radius = Math.clamp(radius, 1, 16);
        blocksPerTick = Math.clamp(blocksPerTick, 1, 256);
        tickDelay = Math.clamp(tickDelay, 0, 200);
        if (ignoredBlocks == null) {
            ignoredBlocks = new ArrayList<>();
        } else {
            ignoredBlocks = new ArrayList<>(ignoredBlocks);
        }
        refreshIgnoredCache();
        return this;
    }
}

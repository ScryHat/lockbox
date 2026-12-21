package io.github.product17.lockbox;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.level.storage.TagValueInput;
import org.slf4j.Logger;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Only the one-use reference travels with the item. No inventory or loot table is sent to clients. */
public final class PreservedChests extends SavedData {
    private static final Logger LOG = LogUtils.getLogger();
    private static final String ID = "lockbox:sealed_chest";
    private static final SavedDataType<PreservedChests> TYPE = new SavedDataType<>(
            Identifier.parse("lockbox:preserved_chests"), () -> new PreservedChests(Map.of()),
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, CompoundTag.CODEC)
                    .xmap(PreservedChests::new, storage -> storage.entries),
            DataFixTypes.SAVED_DATA_COMMAND_STORAGE);
    private final Map<UUID, CompoundTag> entries;

    private PreservedChests(Map<UUID, CompoundTag> entries) {
        this.entries = new HashMap<>(entries);
    }

    public static void drop(ServerLevel level, ChestBlockEntity chest) {
        if (!level.getGameRules().get(GameRules.BLOCK_DROPS)) return;
        var storage = level.getServer().getDataStorage().computeIfAbsent(TYPE);
        var id = UUID.randomUUID();
        // Unlike the full chunk save this excludes jam history, and never rolls pending loot.
        var data = chest.saveWithoutMetadata(level.registryAccess());
        data.putBoolean("lockbox:trapped", chest.getBlockState().is(Blocks.TRAPPED_CHEST));
        storage.entries.put(id, data);
        storage.setDirty();

        var item = new ItemStack(chest.getBlockState().getBlock());
        item.set(DataComponents.MAX_STACK_SIZE, 1);
        item.set(DataComponents.ITEM_NAME, Component.translatable("item.lockbox.sealed_chest", item.getHoverName()));
        CustomData.update(DataComponents.CUSTOM_DATA, item, tag -> tag.store(ID, UUIDUtil.CODEC, id));
        Block.popResource(level, chest.getBlockPos(), item);
    }

    public static void restore(ServerLevel level, ChestBlockEntity chest, ItemStack item) {
        var custom = item.get(DataComponents.CUSTOM_DATA);
        if (custom == null) return;
        var id = custom.copyTag().read(ID, UUIDUtil.CODEC);
        if (id.isEmpty()) return;
        var storage = level.getServer().getDataStorage().computeIfAbsent(TYPE);
        var data = storage.entries.get(id.get());
        if (data == null || data.getBooleanOr("lockbox:trapped", false) != chest.getBlockState().is(Blocks.TRAPPED_CHEST)) {
            LOG.warn("Cannot restore unknown, already placed or mismatched sealed chest at {}", chest.getBlockPos());
            return;
        }
        try (var reporter = new ProblemReporter.ScopedCollector(chest.problemPath(), LOG)) {
            chest.loadWithComponents(TagValueInput.create(reporter, level.registryAccess(), data));
        }
        storage.entries.remove(id.get());
        storage.setDirty();
        chest.setChanged();
        var state = chest.getBlockState();
        level.sendBlockUpdated(chest.getBlockPos(), state, state, Block.UPDATE_CLIENTS);
    }
}

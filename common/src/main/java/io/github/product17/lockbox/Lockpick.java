package io.github.product17.lockbox;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.enchantment.Enchantment;

public final class Lockpick extends Item {
    public static final ResourceKey<Enchantment> ONE_LAST_TURN = ResourceKey.create(Registries.ENCHANTMENT,
            Identifier.parse("lockbox:one_last_turn"));
    private static final String COMMITTED = "lockbox:committed";

    public Lockpick(Properties properties) {
        super(properties.durability(100));
    }

    static boolean committed(ItemStack pick) {
        var data = pick.get(DataComponents.CUSTOM_DATA);
        return data != null && data.copyTag().getBooleanOr(COMMITTED, false);
    }

    static void commit(ItemStack pick) {
        CustomData.update(DataComponents.CUSTOM_DATA, pick, tag -> tag.putBoolean(COMMITTED, true));
    }

    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, EquipmentSlot slot) {
        // A saved or copied final-turn stack must never become a fresh enchanted pick.
        if (committed(stack) && owner instanceof ServerPlayer player && !PuzzleSessions.owns(player, stack)) {
            stack.shrink(1);
            player.getInventory().setChanged();
        }
    }
}

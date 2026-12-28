package io.github.product17.lockbox;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;

/** Entity types, which moved to another class in Minecraft 26.2. */
public final class EntityCompat {
    public static final EntityType<Player> PLAYER = EntityType.PLAYER;
    public static final EntityType<ItemEntity> ITEM = EntityType.ITEM;

    private EntityCompat() {}
}

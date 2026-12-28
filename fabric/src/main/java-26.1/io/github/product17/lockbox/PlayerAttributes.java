package io.github.product17.lockbox;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;

import java.util.List;

final class PlayerAttributes {
    /**
     * Only Fabric API's builds for 26.1.2 can modify an entity's attributes, and this jar also runs on 26.1. So replace
     * the player's, keeping everything that vanilla and other mods have put there so far.
     */
    static void add(List<Holder<Attribute>> attributes) {
        var current = DefaultAttributes.getSupplier(EntityCompat.PLAYER);
        var builder = AttributeSupplier.builder();
        BuiltInRegistries.ATTRIBUTE.listElements().filter(current::hasAttribute)
                .forEach(attribute -> builder.add(attribute, current.getBaseValue(attribute)));
        attributes.forEach(builder::add);
        FabricDefaultAttributeRegistry.register(EntityCompat.PLAYER, builder);
    }

    private PlayerAttributes() {}
}

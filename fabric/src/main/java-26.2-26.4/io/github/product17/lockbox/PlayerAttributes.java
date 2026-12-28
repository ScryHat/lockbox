package io.github.product17.lockbox;

import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.ai.attributes.Attribute;

import java.util.List;

final class PlayerAttributes {
    static void add(List<Holder<Attribute>> attributes) {
        FabricDefaultAttributeRegistry.MODIFY.register(context -> context.modify(EntityCompat.PLAYER,
                (type, builder) -> attributes.forEach(builder::add)));
    }

    private PlayerAttributes() {}
}

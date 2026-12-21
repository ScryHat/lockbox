package io.github.product17.lockbox;

import io.github.product17.lockbox.mixin.EquipmentAccessor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.Locale;

public enum PickingAttribute {
    PRECISION(100), CONTROL(100), CHANCE(100), TIME(86400);

    public final ResourceKey<Attribute> key;
    private final int limit;

    PickingAttribute(int limit) {
        this.limit = limit;
        key = ResourceKey.create(Registries.ATTRIBUTE, Identifier.fromNamespaceAndPath("lockbox", name().toLowerCase(Locale.ROOT)));
    }

    public Attribute create() {
        return new RangedAttribute("attribute.lockbox." + key.identifier().getPath(), 0, 0, limit).setSyncable(true);
    }

    public static LockpickingSettings.Bonuses snapshot(Player player) {
        return new LockpickingSettings.Bonuses(PRECISION.value(player), CONTROL.value(player),
                CHANCE.value(player), TIME.value(player));
    }

    private double value(Player player) {
        var holder = BuiltInRegistries.ATTRIBUTE.getOrThrow(key);
        var attribute = player.getAttribute(holder);
        var snapshot = new AttributeInstance(holder, ignored -> {});
        snapshot.replaceFrom(attribute);
        // A hotbar change and right-click can arrive before vanilla's equipment update tick.
        var previous = ((EquipmentAccessor) player).lockbox$lastEquipment();
        for (var slot : EquipmentSlot.VALUES) {
            ItemStack old = previous.get(slot);
            if (!old.isEmpty()) old.forEachModifier(slot, (type, modifier) -> {
                if (type.equals(holder)) snapshot.removeModifier(modifier.id());
            });
        }
        for (var slot : EquipmentSlot.VALUES) {
            var stack = player.getItemBySlot(slot);
            if (!stack.isEmpty() && !stack.isBroken()) stack.forEachModifier(slot, (type, modifier) -> {
                if (type.equals(holder)) {
                    snapshot.removeModifier(modifier.id());
                    snapshot.addTransientModifier(modifier);
                }
            });
        }
        return snapshot.getValue();
    }
}

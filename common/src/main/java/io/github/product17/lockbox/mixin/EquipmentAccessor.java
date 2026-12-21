package io.github.product17.lockbox.mixin;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;

@Mixin(LivingEntity.class)
public interface EquipmentAccessor {
    @Accessor("lastEquipmentItems")
    Map<EquipmentSlot, ItemStack> lockbox$lastEquipment();
}

package io.github.product17.lockbox;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;

public final class LockboxFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        for (var stat : PickingAttribute.values()) {
            var holder = Registry.registerForHolder(BuiltInRegistries.ATTRIBUTE, stat.key, stat.create());
            FabricDefaultAttributeRegistry.MODIFY.register(context ->
                    context.modify(EntityTypes.PLAYER, (type, builder) -> builder.add(holder)));
        }
        PayloadTypeRegistry.clientboundPlay().register(PuzzleState.TYPE, PuzzleState.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(PuzzleState.Action.TYPE, PuzzleState.Action.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(PuzzleState.Action.TYPE, (action, context) ->
                context.server().execute(() -> PuzzleSessions.input(context.player(), action)));
        var pick = ResourceKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("lockbox", "lockpick"));
        Registry.register(BuiltInRegistries.ITEM, pick, new Lockpick(new Item.Properties().setId(pick)));
        for (var tier : LockpickingSettings.Difficulty.values()) {
            var id = ResourceKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("lockbox", SkeletonKey.name(tier)));
            Registry.register(BuiltInRegistries.ITEM, id, new SkeletonKey(new Item.Properties().setId(id), tier));
        }
        ServerLifecycleEvents.SERVER_STARTED.register(Lockbox::reload);
        ServerLifecycleEvents.SERVER_STOPPING.register(PuzzleSessions::stopping);
        ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, resources, success) -> {
            if (success) Lockbox.reload(server, resources);
        });
        CommandRegistrationCallback.EVENT.register((dispatcher, access, environment) -> Lockbox.register(dispatcher));
    }
}

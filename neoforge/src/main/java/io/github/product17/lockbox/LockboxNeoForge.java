package io.github.product17.lockbox;

import net.neoforged.fml.common.Mod;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityTypes;
import net.neoforged.neoforge.event.entity.EntityAttributeModificationEvent;

@Mod("lockbox")
public final class LockboxNeoForge {
    public LockboxNeoForge(IEventBus bus) {
        var attributes = DeferredRegister.create(Registries.ATTRIBUTE, "lockbox");
        for (var stat : PickingAttribute.values()) {
            var holder = attributes.register(stat.key.identifier().getPath(), stat::create);
            bus.addListener((EntityAttributeModificationEvent event) -> event.add(EntityTypes.PLAYER, holder));
        }
        attributes.register(bus);
        bus.addListener((RegisterPayloadHandlersEvent event) -> {
            var registrar = event.registrar("1");
            registrar.playToServer(PuzzleState.Action.TYPE, PuzzleState.Action.CODEC, (action, context) ->
                    context.enqueueWork(() -> PuzzleSessions.input((ServerPlayer) context.player(), action)));
            registrar.playToClient(PuzzleState.TYPE, PuzzleState.CODEC, (state, context) ->
                    context.enqueueWork(() -> LockboxNeoClient.receive(state)));
        });
        var items = DeferredRegister.createItems("lockbox");
        items.registerItem("lockpick", Lockpick::new);
        for (var tier : LockpickingSettings.Difficulty.values()) {
            items.registerItem(SkeletonKey.name(tier), properties -> new SkeletonKey(properties, tier));
        }
        items.register(bus);
        NeoForge.EVENT_BUS.addListener((ServerStartedEvent event) -> Lockbox.reload(event.getServer()));
        NeoForge.EVENT_BUS.addListener((ServerStoppingEvent event) -> PuzzleSessions.stopping(event.getServer()));
        NeoForge.EVENT_BUS.addListener((OnDatapackSyncEvent event) -> {
            if (event.getPlayer() == null) Lockbox.reload(event.getPlayerList().getServer());
        });
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent event) -> Lockbox.register(event.getDispatcher()));
    }
}

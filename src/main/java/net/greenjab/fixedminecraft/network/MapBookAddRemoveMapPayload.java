package net.greenjab.fixedminecraft.network;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.greenjab.fixedminecraft.FixedMinecraft;
import net.greenjab.fixedminecraft.registry.item.map_book.MapBookContents;
import net.greenjab.fixedminecraft.registry.item.map_book.MapBookState;
import net.greenjab.fixedminecraft.registry.item.map_book.MapBookStateManager;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.util.Prediction;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.maps.MapId;
import org.jspecify.annotations.NonNull;

public record MapBookAddRemoveMapPayload(int book_id, int map_id, boolean add) implements CustomPacketPayload {
    public static final Type<MapBookAddRemoveMapPayload> PACKET_ID = new Type<>(FixedMinecraft.id("map_remove"));

    public static final StreamCodec<RegistryFriendlyByteBuf, MapBookAddRemoveMapPayload> PACKET_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT,
            MapBookAddRemoveMapPayload::book_id,
            ByteBufCodecs.VAR_INT,
            MapBookAddRemoveMapPayload::map_id,
            ByteBufCodecs.BOOL,
            MapBookAddRemoveMapPayload::add,
            MapBookAddRemoveMapPayload::new
    );

    @Override public @NonNull Type<? extends CustomPacketPayload> type() {
        return PACKET_ID;
    }

    public static void register() {
        PayloadTypeRegistry.serverboundPlay().register(PACKET_ID, PACKET_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(PACKET_ID, MapBookAddRemoveMapPayload::onRequest);
    }
    private static void onRequest(MapBookAddRemoveMapPayload payload, ServerPlayNetworking.Context context) {
        MapBookState state = MapBookStateManager.INSTANCE.getMapBookState(FixedMinecraft.SERVER, payload.book_id);
        if (payload.add) {
            state.setMapToAdd(payload.map_id);
        } else {
            state.removeMapID(payload.map_id);
            ItemStack stack = MapBookContents.createMap(payload.map_id(), FixedMinecraft.SERVER.overworld());
            stack.set(DataComponents.MAP_ID, new MapId(payload.map_id));

            AbstractContainerMenu menu = context.player().containerMenu;
            ItemStack carried = menu.getCarried();
            if (!carried.isEmpty() && !context.player().isCreative()) context.player().drop(carried, true, Prediction.PREDICTED);
            if (!context.player().isCreative()) menu.setCarried(stack);
            menu.slotsChanged(context.player().getInventory());
        }
    }
}

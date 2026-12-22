package net.greenjab.fixedminecraft.registry.item.map_book;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.greenjab.fixedminecraft.FixedMinecraft;
import net.greenjab.fixedminecraft.network.MapBookAddRemoveMapPayload;
import net.greenjab.fixedminecraft.registry.registries.ItemRegistry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import org.jspecify.annotations.Nullable;

import java.util.concurrent.atomic.AtomicReference;

public final class MapBookContents implements  TooltipComponent {
    public static final MapBookContents EMPTY = new MapBookContents(-1);

    public static final Codec<MapBookContents> CODEC = Codec.INT.xmap(MapBookContents::new, contents -> contents.id);
    public static final StreamCodec<ByteBuf, MapBookContents> STREAM_CODEC = ByteBufCodecs.VAR_INT.map(MapBookContents::new, contents -> contents.id);
    public int id;
    private int selectedItem;
    private int selectedID;

    private MapBookContents(final int id, final int selectedItem) {
        this.id = id;
        this.selectedItem = selectedItem;
        this.selectedID = -1;
    }

    public MapBookContents(final int id) {
        this(id, -1);
    }

    public static boolean canItemBeInMapBook(int id, final ItemStack itemToAdd, Player player) {
        if (itemToAdd.getComponents().has(DataComponents.MAP_ID)) {
            int map_id = itemToAdd.getComponents().get(DataComponents.MAP_ID).id();
            if (map_id == -1) return false;
            MapBookState state = player.level().isClientSide()?MapBookStateManager.INSTANCE.getClientMapBookState(id):
                    MapBookStateManager.INSTANCE.getMapBookState(FixedMinecraft.SERVER, id);
            if (MapItem.getSavedData(itemToAdd, player.level()).locked)return false;
            if (state!=null) {
                for (int maps : state.mapIDs) if (map_id == maps) return false;
            }
            return true;
        }
        return false;
    }

    public int getNumberOfItemsToShow() {
        int numberOfItemStacks = MapBookStateManager.INSTANCE.getClientMapBookState(id).mapIDs.size();
        int availableItemsToShow = numberOfItemStacks > 18 ? 17 : 18;
        return Math.min(numberOfItemStacks, availableItemsToShow);
    }

    public int getSelectedItemIndex() {
        return this.selectedItem;
    }

    public void setSelectedID(int id) {
        this.selectedID = id;
    }

    @Override
    public boolean equals(final Object obj) {
        if (this == obj) {
            return true;
        } else {
            return obj instanceof MapBookContents contents && this.id == contents.id;
        }
    }

    @Override
    public int hashCode() {
        return this.id;
    }

    @Override
    public String toString() {
        return "MapBookContents" + this.id;
    }

    public boolean tryTransfer(final Slot slot, final Player player) {
        ItemStack other = slot.getItem();
        return MapBookContents.canItemBeInMapBook(this.id, other, player) &&
               this.tryInsert(slot.safeTake(other.getCount(), 1, player), player);
    }

    public boolean tryInsert(final ItemStack itemsToAdd, Player player) {
        if (!MapBookContents.canItemBeInMapBook(this.id, itemsToAdd, player)) return false;
        if (player.level().isClientSide()) {
            MapBookState state = MapBookStateManager.INSTANCE.getClientMapBookState(this.id);
            if (state == null) return false;
            state.addMapID(itemsToAdd.get(DataComponents.MAP_ID).id());
            ClientPlayNetworking.send(new MapBookAddRemoveMapPayload(this.id, itemsToAdd.get(DataComponents.MAP_ID).id(), true));
        }
        itemsToAdd.shrink(1);
        return true;
    }

    public @Nullable ItemStack removeOne(Level level) {
        if (selectedID==-1) return null;
        MapBookState state = MapBookStateManager.INSTANCE.getClientMapBookState(this.id);
        state.removeMapID(selectedID);
        ClientPlayNetworking.send(new MapBookAddRemoveMapPayload(this.id, this.selectedID, false));
        this.toggleSelectedItem(-1);
        return createMap(selectedID, level);
    }

    public static ItemStack createMap(int map_id, Level level) {
        AtomicReference<Item> item = new AtomicReference<>(Items.FILLED_MAP);
        ItemStack stack = item.get().getDefaultInstance();
        stack.set(DataComponents.MAP_ID, new MapId(map_id));
        return stack;
    }

    private boolean indexIsOutsideAllowedBounds(final int selectedItem) {
        return selectedItem < 0 || selectedItem >= MapBookStateManager.INSTANCE.getClientMapBookState(id).mapIDs.size();
    }

    public void toggleSelectedItem(final int selectedItem) {
        this.selectedItem = this.selectedItem != selectedItem && !this.indexIsOutsideAllowedBounds(selectedItem) ? selectedItem : -1;
    }
}

package net.greenjab.fixedminecraft.map_book;

import net.greenjab.fixedminecraft.registry.item.map_book.MapBookContents;
import net.greenjab.fixedminecraft.registry.item.map_book.MapBookItem;
import net.greenjab.fixedminecraft.registry.registries.ItemRegistry;
import net.minecraft.client.ScrollWheelHandler;
import net.minecraft.client.gui.ItemSlotMouseAction;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector2i;
import org.jspecify.annotations.NonNull;

public class MapBookMouseActions implements ItemSlotMouseAction {
    private final ScrollWheelHandler scrollWheelHandler;

    public MapBookMouseActions() {
        this.scrollWheelHandler = new ScrollWheelHandler();
    }

    @Override
    public boolean matches(final Slot slot) {
        return slot.getItem().is(ItemRegistry.MAP_BOOK);
    }

    @Override
    public boolean onMouseScrolled(final double scrollX, final double scrollY, final int slotIndex, final ItemStack itemStack) {
        int id = itemStack.getOrDefault(ItemRegistry.MAP_BOOK_ID, MapBookContents.EMPTY).id;
        if (id==-1) return false;
        int amountOfShownItems = MapBookItem.getNumberOfItemsToShow(itemStack);
        if (amountOfShownItems == 0) return false;
        Vector2i wheelXY = this.scrollWheelHandler.onMouseScroll(scrollX, scrollY);
        int wheel = wheelXY.y == 0 ? -wheelXY.x : wheelXY.y;
        if (wheel != 0) {
            int selectedItem = MapBookItem.getSelectedItemIndex(itemStack);
            int updatedSelectedItem = ScrollWheelHandler.getNextScrollWheelSelection(wheel, selectedItem, amountOfShownItems);
            if (selectedItem != updatedSelectedItem) {
                MapBookItem.toggleSelectedItem(itemStack, updatedSelectedItem);
            }
        }
        return true;
    }

    @Override
    public void onStopHovering(final Slot hoveredSlot) {
        this.unselectedMapBookItem(hoveredSlot.getItem());
    }

    @Override
    public void onSlotClicked(final @NonNull Slot slot, final @NonNull ContainerInput containerInput) {
        if (containerInput == ContainerInput.QUICK_MOVE || containerInput == ContainerInput.SWAP) {
            this.unselectedMapBookItem(slot.getItem());
        }
    }

    public void unselectedMapBookItem(final ItemStack mapBookItem) {
        MapBookItem.clearSelection(mapBookItem);
    }
}


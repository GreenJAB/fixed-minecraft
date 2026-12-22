package net.greenjab.fixedminecraft.map_book;


import com.google.common.collect.ComparisonChain;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.greenjab.fixedminecraft.network.MapBookPlayer;
import net.greenjab.fixedminecraft.registry.item.map_book.MapBookContents;
import net.greenjab.fixedminecraft.registry.item.map_book.MapBookState;
import net.greenjab.fixedminecraft.registry.item.map_book.MapBookStateManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.DefaultTooltipPositioner;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.MapRenderState;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.saveddata.maps.MapDecoration;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3x2fStack;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Unique;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;

@Environment(EnvType.CLIENT)
public class MapBookTooltipComponent implements ClientTooltipComponent {
     private static final Identifier SLOT_HIGHLIGHT_BACK_SPRITE = Identifier.withDefaultNamespace("container/bundle/slot_highlight_back");
    private static final Identifier SLOT_HIGHLIGHT_FRONT_SPRITE = Identifier.withDefaultNamespace("container/bundle/slot_highlight_front");
    private static final Identifier SLOT_BACKGROUND_SPRITE = Identifier.withDefaultNamespace("container/bundle/slot_background");
    private final MapBookContents contents;
    private final List<ItemStackTemplate> items;

    public MapBookTooltipComponent(final MapBookContents contents) {
        this.contents = contents;
        this.items = createMapStacks(contents.id);
    }

    private static List<ItemStackTemplate> createMapStacks(int id) {
        MapBookState state = MapBookStateManager.INSTANCE.getClientMapBookState(id);
        List<ItemStackTemplate> list = new ArrayList<>(List.of());
        if (state!=null) {
            for (int map_id : state.mapIDs) {
                ItemStack stack = MapBookContents.createMap(map_id, Minecraft.getInstance().level);
                list.add(ItemStackTemplate.fromNonEmptyStack(stack));
            }

            MapBookPlayer player = new MapBookPlayer();
            player.setPlayer(Minecraft.getInstance().player);
            String dim = player.dimension.isEmpty() ? "minecraft:overworld" : player.dimension;
            Vec3 pos = new Vec3(player.x, player.y, player.z);
            if (!state.marker.dimension.isEmpty()) {
                dim = state.marker.dimension;
                pos = new Vec3(state.marker.x, state.marker.y, state.marker.z);
            }
            final String d = dim;
            final Vec3 p = pos;
            list.sort((o1, o2) -> {

                int i1 = o1.getOrDefault(DataComponents.MAP_ID, new MapId(-1)).id();
                int i2 = o2.getOrDefault(DataComponents.MAP_ID, new MapId(-1)).id();
                MapItemSavedData m1 = Minecraft.getInstance().level.getMapData(new MapId(i1));
                MapItemSavedData m2 = Minecraft.getInstance().level.getMapData(new MapId(i2));

                if (m1 != null && m2 != null) {
                    boolean dim1 = !d.contains(m1.dimension.identifier().toString());
                    boolean dim2 = !d.contains(m2.dimension.identifier().toString());

                    double d1 = getDistanceToEdgeOfMap(m1, p);
                    double d2 = getDistanceToEdgeOfMap(m2, p);
                    if (d1 < 0.0) d1 = -1.0;
                    if (d2 < 0.0) d2 = -1.0;

                    return ComparisonChain.start()
                            .compareFalseFirst(dim1, dim2)
                            .compare(d1, d2)
                            .compare(m1.scale, m2.scale)
                            .result();
                }
                else return ComparisonChain.start().compareFalseFirst(m1 != null, m2 != null).result();
            });
        }
        return list;
    }
    private void resetItems() {
        this.items.clear();
        List<ItemStackTemplate> newItems = createMapStacks(this.contents.id);
        this.items.addAll(newItems);
    }
    private static double getDistanceToEdgeOfMap(MapItemSavedData mapState, Vec3 pos) {
        return Math.max(
                Math.abs(pos.x - mapState.centerX),
                Math.abs(pos.z - mapState.centerZ)
        ) - (64 * Math.pow(2, mapState.scale));
    }

    public int size() {
        return this.items.size();
    }

    @Unique
    private int sizeX(){
        return Math.min(size(), 3);
    }

    @Override
    public int getHeight(final @NonNull Font font) {
        return this.items.isEmpty() ? 0 : this.backgroundHeight();
    }

    @Override
    public int getWidth(final @NonNull Font font) {
        return Math.max(96,  sizeX()*20 + (this.items.isEmpty() ? 0:128+5));
    }

    @Override
    public boolean showTooltipWithItemInHand() {
        return true;
    }

    private int backgroundHeight() {
        return this.itemGridHeight()+4;
    }

    private int itemGridHeight() {
        return this.items.isEmpty()?0:128;
    }

    private int gridSizeY() {
        return Mth.positiveCeilDiv(this.slotCount(), sizeX());
    }

    private int slotCount() {
        return Math.min(18, this.size());
    }

    @Override
    public void extractImage(final @NonNull Font font, final int x, final int y, final int w, final int h, final @NonNull GuiGraphicsExtractor graphics) {
        if (Minecraft.getInstance().gui.hud.getGuiTicks()%10==0) resetItems();
        if (this.items.isEmpty()) return;
        if (this.contents.getSelectedItemIndex()!=-1) this.contents.setSelectedID(this.items.get(this.contents.getSelectedItemIndex()).getOrDefault(DataComponents.MAP_ID, new MapId(-1)).id());
        this.extractBundleWithItemsTooltip(font, x, y, w, h, graphics);
    }

    public int getNumberOfItemsToShow() {
        int numberOfItemStacks = this.size();
        int availableItemsToShow = numberOfItemStacks > 18 ? 17 : 18;
        return Math.min(numberOfItemStacks, availableItemsToShow);
    }

    private void extractBundleWithItemsTooltip(
            final Font font, final int x, final int y, final int w, final int h, final GuiGraphicsExtractor graphics
    ) {
        boolean isOverflowing = this.size() > 18;
        List<ItemStackTemplate> shownItems = this.getShownItems(getNumberOfItemsToShow());
        int slotNumber = 0;

        for (int rowNumber = 0; rowNumber < this.gridSizeY(); rowNumber++) {
            for (int columnNumber = 0; columnNumber < sizeX(); columnNumber++) {
                int drawX = x + columnNumber * 20;
                int drawY = y + rowNumber * 20;
                if (shouldRenderSurplusText(isOverflowing, slotNumber)) {
                    extractCount(drawX, drawY, this.getAmountOfHiddenItems(shownItems), font, graphics);
                } else if (shouldRenderItemSlot(shownItems, slotNumber)) {
                    this.extractSlot(slotNumber, drawX, drawY, shownItems, slotNumber, font, graphics);
                    slotNumber++;
                }
            }
        }

        this.extractSelectedItemTooltip(font, graphics, x, y, w);
    }

    private List<ItemStackTemplate> getShownItems(final int amountOfItemsToShow) {
        int lastToDisplay = Math.min(this.size(), amountOfItemsToShow);
        return this.items.subList(0, lastToDisplay);
    }

    private static boolean shouldRenderSurplusText(final boolean isOverflowing, final int slotNumber) {
        return isOverflowing && slotNumber == 17;
    }

    private static boolean shouldRenderItemSlot(final List<? extends ItemInstance> shownItems, final int slotNumber) {
        return shownItems.size() >= slotNumber;
    }

    private int getAmountOfHiddenItems(final List<ItemStackTemplate> shownItems) {
        return this.items.stream().skip(shownItems.size()).mapToInt(ItemInstance::count).sum();
    }

    private void extractSlot(
            final int slotNumber,
            final int drawX,
            final int drawY,
            final List<ItemStackTemplate> shownItems,
            final int slotIndex,
            final Font font,
            final GuiGraphicsExtractor graphics
    ) {
        if (slotNumber>=shownItems.size()) return;
        boolean hasHighlight = slotNumber == this.contents.getSelectedItemIndex();
        ItemStack item = shownItems.get(slotNumber).create();
        if (hasHighlight) {
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SLOT_HIGHLIGHT_BACK_SPRITE, drawX, drawY, 24, 24);
        } else {
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SLOT_BACKGROUND_SPRITE, drawX, drawY, 24, 24);
        }

        graphics.item(item, drawX + 4, drawY + 4, slotIndex);
        graphics.itemDecorations(font, item, drawX + 4, drawY + 4);
        if (hasHighlight) {
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SLOT_HIGHLIGHT_FRONT_SPRITE, drawX, drawY, 24, 24);
        }
    }

    private static void extractCount(final int drawX, final int drawY, final int hiddenItemCount, final Font font, final GuiGraphicsExtractor graphics) {
        if (hiddenItemCount<100) graphics.centeredText(font, "+" + hiddenItemCount, drawX + 12, drawY + 10, -1);
        else graphics.centeredText(font, "+++", drawX + 12, drawY + 10, -1);
    }

    public @Nullable ItemStackTemplate getSelectedItem() {
        return this.contents.getSelectedItemIndex() == -1 ? null : this.items.get(this.contents.getSelectedItemIndex());
    }

    private void extractSelectedItemTooltip(final Font font, final GuiGraphicsExtractor graphics, final int x, final int y, final int w) {
        ItemStackTemplate selectedItem = getSelectedItem();
        if (selectedItem != null) {
            ItemStack itemStack = selectedItem.create();
            Component selectedItemName = itemStack.getStyledHoverName();
            if (itemStack.has(DataComponents.MAP_ID)) {
                MutableComponent nameWithId = Component.empty();
                nameWithId.append(selectedItemName);
                nameWithId.append(Component.literal(" #" + itemStack.get(DataComponents.MAP_ID).id()));
                selectedItemName = nameWithId;
            }
            int textWidth = font.width(selectedItemName.getVisualOrderText());
            int centerTooltip = x + w / 2 - 10;
            ClientTooltipComponent selectedItemNameTooltip = ClientTooltipComponent.create(selectedItemName.getVisualOrderText());
            graphics.tooltip(
                    font,
                    List.of(selectedItemNameTooltip),
                    centerTooltip - textWidth / 2,
                    y - 15,
                    DefaultTooltipPositioner.INSTANCE,
                    itemStack.get(DataComponents.TOOLTIP_STYLE),
                    false
            );
        }
        if (selectedItem == null) selectedItem = items.getFirst();
        if (selectedItem != null) {
            ItemStack itemStack = selectedItem.create();
            if (itemStack.has(DataComponents.MAP_ID)) {
                MapId mapId = itemStack.get(DataComponents.MAP_ID);
                MapItemSavedData mapData = mapId == null ? null : MapItem.getSavedData(mapId, Minecraft.getInstance().player.level());
                if (mapId != null && mapData != null) {
                    MapRenderState mapRenderState = new MapRenderState();
                    Minecraft.getInstance().getMapRenderer().extractRenderState(mapId, mapData, mapRenderState);
                    Matrix3x2fStack matrix = graphics.pose();
                    matrix.pushMatrix();
                    matrix.translate(x+sizeX()*20+4, y);
                    graphics.map(mapRenderState);

                    for (MapDecoration banner : mapData.getDecorations()) {
                        if (banner.type().getRegisteredName().contains("player") && !isInsideMap(banner.x(), banner.y())) continue;
                        matrix.pushMatrix();
                        matrix.translate(64+banner.x()/2f, 64+banner.y()/2f);
                        matrix.rotate((float) (Math.PI / 180.0) * (180+banner.rot() * 360 / 16.0F));
                        matrix.translate(-4f, -4f);
                        matrix.scale(8.0f, 8.0f);
                        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, Identifier.parse(
                                        "hud/locator_bar_dot/map_decorations/" + banner.getSpriteLocation().getPath()),
                                0, 0, 1, 1, -1);
                        matrix.popMatrix();

                        if (banner.name().isPresent()) {
                            Font textRenderer = Minecraft.getInstance().font;
                            Component text = banner.name().get();
                            int o = textRenderer.width(text);
                            matrix.pushMatrix();
                            matrix.translate(64+banner.x()/2f, 64+banner.y()/2f);
                            matrix.scale(0.5f, 0.5f);
                            matrix.translate(-o / 2f, 10.0f);
                            graphics.fill(- 1, - 1, o, 9, (new Color(50, 50, 50, 150)).hashCode());
                            graphics.text(textRenderer, text, 0, 0, -1, true);
                            matrix.popMatrix();
                        }
                    }
                    matrix.popMatrix();
                }
            }
        }
    }
    private static boolean isInsideMap(final float xd, final float yd) {
        return xd > -127.0F && yd > -127.0F && xd < 127.0F && yd < 127.0F;
    }
}

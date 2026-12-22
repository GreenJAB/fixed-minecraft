package net.greenjab.fixedminecraft.registry.item.map_book;

import net.greenjab.fixedminecraft.FixedMinecraft;
import net.greenjab.fixedminecraft.registry.registries.ItemRegistry;
import net.greenjab.fixedminecraft.network.MapBookOpenPayload;
import net.greenjab.fixedminecraft.network.MapBookSyncPayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.jspecify.annotations.NonNull;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.Optional;
import java.util.function.Consumer;

public class MapBookItem extends Item {
    public MapBookItem(Properties settings) {
        super(settings);
    }

    @Override
    public @NonNull InteractionResult useOn(UseOnContext context) {
        BlockState blockState = context.getLevel().getBlockState(context.getClickedPos());

        if (blockState.is(BlockTags.BANNERS)) {
            if (!context.getLevel().isClientSide()) {
                MapStateData mapStateData = this.getNearestMap(context.getItemInHand(), context.getLevel(), Vec3.atCenterOf(context.getClickedPos()));
                MapItemSavedData mapState = mapStateData.mapState;
                if (mapState != null && !mapState.toggleBanner(context.getLevel(), context.getClickedPos())) {
                    return InteractionResult.FAIL;
                }
            }

            return InteractionResult.SUCCESS;
        } else {
            return super.useOn(context);
        }
    }

    @Override
    public @NonNull InteractionResult use(@NonNull Level world, @NonNull Player user, @NonNull InteractionHand hand) {
        if (!world.isClientSide()) {
            ServerPlayer player = (ServerPlayer) user;
            ItemStack item = user.getItemInHand(hand);
            ItemStack otherHand = hand == InteractionHand.MAIN_HAND ? player.getOffhandItem() : player.getMainHandItem();

            boolean openMap = true;
            MapBookState state = getOrCreateMapBookState(item, FixedMinecraft.SERVER);
            if (state.mapIDs.isEmpty()) {
                if (addNewMapAtPos(item, (ServerLevel)world, player.position())) {
                    if (otherHand.is(Items.MAP) && !player.hasInfiniteMaterials()) otherHand.shrink(1);
                    player.level().playSound(null, player, SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, player.getSoundSource(), 1.0f, 1.0f);
                    openMap = false;
                }
            } else if (user.isShiftKeyDown()) {
                if (otherHand.getItem() != ItemRegistry.MAP_BOOK && otherHand.has(DataComponents.MAP_ID)) {
                    if (addNewMapID(item, otherHand, (ServerLevel)world)) {
                        if (!player.hasInfiniteMaterials()) otherHand.shrink(1);
                        player.level().playSound(null, player, SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, player.getSoundSource(), 1.0f, 1.0f);
                        openMap = false;
                    }
                } else {
                    ItemStack hasEmtpyMap = getEmptyMap(user);
                    if (hasEmtpyMap.is(Items.MAP)) {
                        if (addNewMapAtPos(item, (ServerLevel)world, player.position())) {
                            if (!player.hasInfiniteMaterials()) hasEmtpyMap.shrink(1);
                            player.level().playSound(null, player, SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, player.getSoundSource(), 1.0f, 1.0f);
                            openMap = false;
                        }
                    }
                }
            }

            this.sendMapUpdates(player, item);
            mapBookSync(player, item);
            if (openMap && this.hasMapBookId(item)) {
                getMapBookState(item, world).update();
                mapBookOpen(player, item);
                player.level().playSound(null, player, SoundEvents.BOOK_PAGE_TURN, player.getSoundSource(), 1.0f, 1.0f);
            }
        }
        return InteractionResult.SUCCESS;
    }

    private ItemStack getEmptyMap(Player playerEntity) {
        ItemStack other = playerEntity.getItemInHand(InteractionHand.OFF_HAND);
        if (other.is(Items.MAP)) return other;
        for (int i = 0;i < playerEntity.getInventory().getContainerSize(); i++) {
            ItemStack item = playerEntity.getInventory().getItem(i);
            if (item.is(Items.MAP)) return item;
        }
        return ItemStack.EMPTY;
    }

    private void sendMapUpdates(ServerPlayer player, ItemStack item) {
        for (MapStateData mapStateData : getMapStates(item, player.level())) sendMapUpdate(player, mapStateData);
    }

    private void sendMapUpdate(ServerPlayer player, MapStateData mapStateData) {
        mapStateData.mapState.getHoldingPlayer(player);
        Packet<?> packet  = mapStateData.mapState.getUpdatePacket(mapStateData.id, player);
        if (packet != null) player.connection.send(packet);
    }

    @Override
    public void inventoryTick(@NonNull ItemStack stack, @NonNull ServerLevel world, @NonNull Entity entity, @Nullable EquipmentSlot slot) {
        if (!world.isClientSide()) {
            if (entity instanceof ServerPlayer player) {
                stack.set(DataComponents.REPAIR_COST, 3);
                int id = getMapBookId(stack);
                if (id != -1) {
                    MapBookState mapBookState = MapBookStateManager.INSTANCE.getMapBookState(world.getServer(), id);
                    if (mapBookState!=null)  mapBookState.addPlayer(player);
                }

                if (!MapBookStateManager.INSTANCE.currentBooks.contains(id)) MapBookStateManager.INSTANCE.currentBooks.add(id);
                if ((slot==EquipmentSlot.MAINHAND||slot==EquipmentSlot.OFFHAND) || ((Player) entity).getOffhandItem() == stack) {
                    for (MapStateData mapStateData : getMapStates(stack, entity.level())) {
                        if (this.getDistanceToEdgeOfMap(mapStateData.mapState, entity.position()) < 128.0) {
                            mapStateData.mapState.tickCarriedBy(player, stack, null);
                            ((MapItem)Items.FILLED_MAP ).update(world, entity, mapStateData.mapState);
                            this.sendMapUpdate(player, mapStateData);
                        }
                    }

                }
                if (world.getGameTime()%21==0) {
                    if (stack.has(DataComponents.MAP_ID)) {
                        stack.set(ItemRegistry.MAP_BOOK_ID, new MapBookContents(stack.get(DataComponents.MAP_ID).id()));
                        stack.remove(DataComponents.MAP_ID);
                    }
                    if (world.getGameTime()%5==0) {
                        for (MapStateData mapStateData : getMapStates(stack, entity.level(), true)) {
                            mapStateData.mapState.tickCarriedBy(player, stack, null);
                            ((MapItem)Items.FILLED_MAP ).update(world, entity, mapStateData.mapState);
                            this.sendMapUpdate(player, mapStateData);
                        }
                    }
                }
            }
        }
    }

    public static ArrayList<MapStateData> getMapStates(ItemStack stack, Level world) {
        return getMapStates(stack, world, false);
    }

    public static ArrayList<MapStateData> getMapStates(ItemStack stack, Level world, boolean all) {
        ArrayList<MapStateData> list = new ArrayList<>();
        MapBookState mapBookState = getMapBookState(stack, world);
        if (mapBookState != null) {
            for (int i : mapBookState.mapIDs) {
                MapItemSavedData mapState = world.getMapData(new MapId(i));
                if (mapState != null) {
                    if (all || world.dimension().identifier().toString().contains(mapState.dimension.identifier().toString())) {
                        list.add(new MapStateData(new MapId(i), mapState));
                    }
                }
            }
        }
        return list;
    }

    private static MapBookState getMapBookState(ItemStack stack, Level world) {
        int id = getMapBookId(stack);
        if (id == -1) return null;
        if (world.isClientSide()) {
            return MapBookStateManager.INSTANCE.getClientMapBookState(id);
        } else if (world.getServer() != null) {
            return MapBookStateManager.INSTANCE.getMapBookState(world.getServer(), id);
        }
        return null;
    }

    public MapStateData getNearestMap(ItemStack stack, Level world, Vec3 pos) {
        double nearestDistance = Double.MAX_VALUE;
        byte nearestScale = 127;
        MapStateData nearestMap = null;
        Iterator<MapStateData> mapStates = getMapStates(stack, world).iterator();
        while (true) {
            MapStateData mapStateData;
            double distance;
            boolean roughlyEqual;
            do {
                do {
                    if (!mapStates.hasNext()) return nearestMap;
                    mapStateData = mapStates.next();
                    distance = this.getDistanceToEdgeOfMap(mapStateData.mapState, pos);
                    if (distance < 0.0) distance = -1.0;
                    roughlyEqual = Math.abs(nearestDistance - distance) < 1.0;
                } while (!(distance < nearestDistance) && !roughlyEqual);
            } while (roughlyEqual && (!(distance < 0.0) || mapStateData.mapState.scale >= nearestScale) && (!(distance > 0.0) || mapStateData.mapState.scale <= nearestScale));
            nearestDistance = distance;
            nearestScale = mapStateData.mapState.scale;
            nearestMap = mapStateData;
        }
    }

    private double getDistanceToEdgeOfMap(MapItemSavedData mapState, Vec3 pos) {
        return Math.max(
                Math.abs(pos.x - mapState.centerX),
                Math.abs(pos.z - mapState.centerZ)
        ) - (64 * Math.pow(2, mapState.scale));
    }

    private boolean hasMapBookId(ItemStack stack) {
        return stack.has(ItemRegistry.MAP_BOOK_ID);
    }

    public static int getMapBookId(ItemStack stack) {
        MapBookContents mapIdComponent = stack.getOrDefault(ItemRegistry.MAP_BOOK_ID, MapBookContents.EMPTY);
        return mapIdComponent.id;
    }

    private int allocateMapBookId(MinecraftServer server) {
        MapBookIdCountsState counts = server.getDataStorage().computeIfAbsent(MapBookIdCountsState.persistentStateType);
        int i = counts.get();
        MapBookStateManager.INSTANCE.putMapBookState(server, i, new MapBookState());
        return i;
    }

    private void setMapBookId(ItemStack stack, int id) {
        stack.set(ItemRegistry.MAP_BOOK_ID, new MapBookContents(id));
    }

    private int createMapBookState(ItemStack stack, MinecraftServer server) {
        int i = this.allocateMapBookId(server);
        this.setMapBookId(stack, i);
        return i;
    }

    private MapBookState getOrCreateMapBookState(ItemStack stack, MinecraftServer server) {
        int id = getMapBookId(stack);
        MapBookState state = id == -1 ? null : MapBookStateManager.INSTANCE.getMapBookState(server, id);
        if (state != null) return state;
        else {
            int i = this.createMapBookState(stack, server);
            return MapBookStateManager.INSTANCE.getMapBookState(server, i);
        }
    }

    private boolean addNewMapAtPos(ItemStack item, ServerLevel world, Vec3 pos) {
        MapBookState state = this.getOrCreateMapBookState(item, world.getServer());
        MapStateData nearestState = this.getNearestMap(item, world, pos);
        if (nearestState != null && nearestState.mapState.scale <= 0
            && !(this.getDistanceToEdgeOfMap(nearestState.mapState, pos) > 0.0)) {
            return false;
        } else {
            ItemStack newMap = MapItem.create(world,
                    (int)Math.floor(pos.x), (int)Math.floor(pos.z), (byte) 0, true, false);
            state.addMapID(newMap.get(DataComponents.MAP_ID).id());
            return true;
        }
    }

    private boolean addNewMapID(ItemStack item, ItemStack filledmap, ServerLevel world) {
        MapId mapId = filledmap.get(DataComponents.MAP_ID);
        MapItemSavedData mapState = world.getMapData(mapId);
        MapBookState state = this.getOrCreateMapBookState(item, world.getServer());
        if (state != null && mapState != null && !mapState.locked) {
            if (!state.mapIDs.contains(mapId.id())) {
                state.addMapID(mapId.id());
                return true;
            }
        }
        return false;
    }

    @Override
    public @NonNull Component getName(@NonNull ItemStack stack) {
        if (this.hasMapBookId(stack)) return super.getName(stack);
        return Component.translatable("item.fixedminecraft.map_book_empty");
    }

    @Override
    public void appendHoverText(@NonNull ItemStack stack, Item.@NonNull TooltipContext context, @NonNull TooltipDisplay displayComponent, @NonNull Consumer<Component> textConsumer, @NonNull TooltipFlag type) {
        int id = getMapBookId(stack);
        if (id != -1) {
            MapBookState mapBookState = MapBookStateManager.INSTANCE.getClientMapBookState(id);
            if (mapBookState != null) textConsumer.accept(Component.translatable("item.fixedminecraft.map_book_tooltip", (id + 1), mapBookState.mapIDs.size()).withStyle(ChatFormatting.GRAY));
        }
    }

    @Override
    public void onCraftedBy(@NonNull ItemStack stack, @NonNull Player player) {
        super.onCraftedBy(stack, player);
        if (player instanceof ServerPlayer serverPlayerEntity) mapBookSync(serverPlayerEntity, stack);
    }

    private void mapBookOpen(ServerPlayer player, ItemStack itemStack) {
        ServerPlayNetworking.send(player, new MapBookOpenPayload(itemStack));
    }

    private void mapBookSync(ServerPlayer player, ItemStack itemStack) {
        MapBookSyncPayload payload = MapBookSyncPayload.of(player, itemStack);
        if (payload != null) ServerPlayNetworking.send(player, payload);
    }

    @Override
    public boolean overrideStackedOnOther(final ItemStack self, final @NonNull Slot slot, final @NonNull ClickAction clickAction, final @NonNull Player player) {
        MapBookContents initialContents = self.get(ItemRegistry.MAP_BOOK_ID);
        if (initialContents == null) return false;

        ItemStack other = slot.getItem();
        if (clickAction == ClickAction.PRIMARY && !other.isEmpty()) {
            if (other.has(DataComponents.MAP_ID)) {
                if (initialContents.tryTransfer(slot, player)) {
                    playInsertSound(player);
                    this.broadcastChangesOnContainerMenu(player);
                }
                playInsertFailSound(player);
                return true;
            }
        }
        return false;
    }
    @Override
    public boolean overrideOtherStackedOnMe(
            final @NonNull ItemStack self, final @NonNull ItemStack other, final @NonNull Slot slot, final @NonNull ClickAction clickAction, final @NonNull Player player, final @NonNull SlotAccess carriedItem
    ) {
        if (clickAction == ClickAction.PRIMARY && other.isEmpty()) {
            toggleSelectedItem(self, -1);
            return false;
        }

        MapBookContents initialContents = self.get(ItemRegistry.MAP_BOOK_ID);
        if (initialContents == null) return false;

        if (clickAction == ClickAction.PRIMARY && !other.isEmpty()) {
            if (other.has(DataComponents.MAP_ID)) {
                if (slot.allowModification(player) && initialContents.tryInsert(other, player)) {
                    playInsertSound(player);
                    this.broadcastChangesOnContainerMenu(player);
                } else playInsertFailSound(player);
                return true;
            }
            return false;
        } else if (clickAction == ClickAction.SECONDARY && other.isEmpty()) {
            if (player.level().isClientSide()) {
                MapBookState state = MapBookStateManager.INSTANCE.getClientMapBookState(initialContents.id);
                if (slot.allowModification(player) && state != null && state.mapIDs.size()>1) {
                    ItemStack removed = initialContents.removeOne(player.level());
                    if (removed != null) {
                        playRemoveOneSound(player);
                        carriedItem.set(removed);
                    }
                }
                this.broadcastChangesOnContainerMenu(player);
            }
            return true;
        } else {
            if (other.has(DataComponents.MAP_ID)) return true;
            toggleSelectedItem(self, -1);
            return false;
        }
    }

    public static void clearSelection(final ItemStack stack) {
        MapBookContents initialContents = stack.get(ItemRegistry.MAP_BOOK_ID);
        if (initialContents != null) initialContents.toggleSelectedItem(-1);
        if (initialContents != null) initialContents.setSelectedID(-1);
    }

    public static void toggleSelectedItem(final ItemStack stack, final int selectedItem) {
        MapBookContents initialContents = stack.get(ItemRegistry.MAP_BOOK_ID);
        if (initialContents != null) initialContents.toggleSelectedItem(selectedItem);
    }

    public static int getSelectedItemIndex(final ItemStack stack) {
        return stack.getOrDefault(ItemRegistry.MAP_BOOK_ID, MapBookContents.EMPTY).getSelectedItemIndex();
    }

    public static int getNumberOfItemsToShow(final ItemStack stack) {
        MapBookContents contents = stack.getOrDefault(ItemRegistry.MAP_BOOK_ID, MapBookContents.EMPTY);
        return contents.getNumberOfItemsToShow();
    }
    private static void playInsertSound(final Entity entity) {
        entity.playSound(SoundEvents.BUNDLE_INSERT, 0.8F, 0.8F + entity.level().getRandom().nextFloat() * 0.4F);
    }

    private static void playRemoveOneSound(final Entity entity) {
        entity.playSound(SoundEvents.BUNDLE_REMOVE_ONE, 0.8F, 0.8F + entity.level().getRandom().nextFloat() * 0.4F);
    }
    private static void playInsertFailSound(final Entity entity) {
        entity.playSound(SoundEvents.BUNDLE_INSERT_FAIL, 1.0F, 1.0F);
    }
    private void broadcastChangesOnContainerMenu(final Player player) {
        AbstractContainerMenu containerMenu = player.containerMenu;
        containerMenu.slotsChanged(player.getInventory());
    }
    @Override
    public @NonNull Optional<TooltipComponent> getTooltipImage(final ItemStack mapbook) {
        TooltipDisplay display = mapbook.getOrDefault(DataComponents.TOOLTIP_DISPLAY, TooltipDisplay.DEFAULT);
        return !display.shows(ItemRegistry.MAP_BOOK_ID)
                ? Optional.empty()
                : Optional.ofNullable(mapbook.get(ItemRegistry.MAP_BOOK_ID)).map(MapBookTooltipData::new);
    }
}

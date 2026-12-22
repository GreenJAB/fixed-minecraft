package net.greenjab.fixedminecraft.mixin.client;

import net.greenjab.fixedminecraft.registry.item.map_book.MapBookContents;
import net.greenjab.fixedminecraft.registry.item.map_book.MapBookTooltipData;
import net.greenjab.fixedminecraft.registry.other.ContainerTooltipData;
import net.greenjab.fixedminecraft.render.ContainerTooltipComponent;
import net.greenjab.fixedminecraft.map_book.MapBookTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.component.ItemContainerContents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientTooltipComponent.class)
public interface ClientTooltipComponentMixin {

    @Inject(method = "create(Lnet/minecraft/world/inventory/tooltip/TooltipComponent;)Lnet/minecraft/client/gui/screens/inventory/tooltip/ClientTooltipComponent;", at = @At(value = "HEAD"), cancellable = true)
    private static void useContainerTooltip(TooltipComponent component, CallbackInfoReturnable<ClientTooltipComponent> cir) {
        if (component instanceof ContainerTooltipData(ItemContainerContents contents)) {
            cir.setReturnValue(new ContainerTooltipComponent(contents));
        } else if (component instanceof MapBookTooltipData(MapBookContents contents)) {
            cir.setReturnValue(new MapBookTooltipComponent(contents));
        }
    }
}

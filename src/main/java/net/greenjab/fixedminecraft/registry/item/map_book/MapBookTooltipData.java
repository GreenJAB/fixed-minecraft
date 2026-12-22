package net.greenjab.fixedminecraft.registry.item.map_book;

import net.minecraft.world.inventory.tooltip.TooltipComponent;

public record MapBookTooltipData(MapBookContents contents) implements TooltipComponent {
}

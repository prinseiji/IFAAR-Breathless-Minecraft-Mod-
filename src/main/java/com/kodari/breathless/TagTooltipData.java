package com.kodari.breathless;

import net.minecraft.world.inventory.tooltip.TooltipComponent;

/** What the tag row under an item's name should show (the client turns it into TagTooltipComponent). */
public record TagTooltipData(String text, int colourA, int colourB, boolean bigName, String name) implements TooltipComponent {
}

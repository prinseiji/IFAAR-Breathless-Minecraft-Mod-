package com.kodari.breathless.client;

import com.kodari.breathless.ModItems;
import com.kodari.breathless.TagSpecs;
import com.kodari.breathless.TagTooltipData;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.rendering.v1.ClientTooltipComponentCallback;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;

/**
 * Tag rows (RELIC, INGREDIENT, ABOMINATION): the row itself is TagTooltipComponent (the game puts it right under the name).
 * This only turns the other lines into the VCR font, and blanks Elijah's sword's name line (the component draws it bigger).
 */
public class TagClient implements ClientModInitializer {
   private static final FontDescription VCR = new FontDescription.Resource(com.kodari.breathless.Breathless.id("vcr"));

   @Override
   public void onInitializeClient() {
      ClientTooltipComponentCallback.EVENT.register(data -> data instanceof TagTooltipData d ? new TagTooltipComponent(d) : null);
      ItemTooltipCallback.EVENT.register((stack, context, type, lines) -> {
         TagTooltipData data = TagSpecs.of(stack);
         if (data == null) {
            return;
         }
         for (int i = 0; i < lines.size(); i++) {
            lines.set(i, Component.empty().withStyle(Style.EMPTY.withFont(VCR)).append(lines.get(i)));
         }
         if (data.bigName() && !lines.isEmpty()) {
            lines.set(0, Component.literal(" "));
         }
      });
   }
}

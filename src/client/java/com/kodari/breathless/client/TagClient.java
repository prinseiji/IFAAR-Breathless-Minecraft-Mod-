package com.kodari.breathless.client;

import com.kodari.breathless.TagSpecs;
import com.kodari.breathless.TagTooltipData;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.rendering.v1.ClientTooltipComponentCallback;
import net.minecraft.network.chat.Component;

/** The tag row is TagTooltipComponent (the game puts it right under the name). Elijah's sword's own name line is blanked: the component draws it bigger. */
public class TagClient implements ClientModInitializer {
   @Override
   public void onInitializeClient() {
      ClientTooltipComponentCallback.EVENT.register(data -> data instanceof TagTooltipData d ? new TagTooltipComponent(d) : null);
      ItemTooltipCallback.EVENT.register((stack, context, type, lines) -> {
         TagTooltipData data = TagSpecs.of(stack);
         if (data != null && data.bigName() && !lines.isEmpty()) {
            lines.set(0, Component.literal(" "));
         }
      });
   }
}

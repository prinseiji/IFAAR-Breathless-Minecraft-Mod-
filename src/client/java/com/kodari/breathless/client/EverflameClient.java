package com.kodari.breathless.client;

import com.kodari.breathless.Breathless;
import com.kodari.breathless.EverflameInit;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/** A small flame beside the hotbar that breathes slowly while you carry an Everflame (no flashing: it fades between about 35% and 80%). */
public class EverflameClient implements ClientModInitializer {
   private static final Identifier FLAME = Breathless.id("textures/item/everflame.png");

   private static boolean carrying(Minecraft mc) {
      if (mc.player == null) {
         return false;
      }
      for (int i = 0; i < mc.player.getInventory().getContainerSize(); i++) {
         if (mc.player.getInventory().getItem(i).is(EverflameInit.EVERFLAME)) {
            return true;
         }
      }
      return false;
   }

   private static void render(GuiGraphicsExtractor g, DeltaTracker tracker) {
      Minecraft mc = Minecraft.getInstance();
      if (!carrying(mc)) {
         return;
      }
      long ms = System.currentTimeMillis();
      // A slow breath: one cycle every ~5 seconds.
      double breath = 0.5 + 0.5 * Math.sin(ms / 800.0);
      int alpha = (int) (90 + 115 * breath);
      int step = (int) ((ms / 220) % 14);
      int frame = step < 8 ? step : 14 - step;
      int x = g.guiWidth() / 2 + 98;
      int y = g.guiHeight() - 20;
      g.blit(RenderPipelines.GUI_TEXTURED, FLAME, x, y, 0.0F, (float) (16 * frame), 16, 16, 16, 16, 16, 128, (alpha << 24) | 0xFFFFFF);
   }

   @Override
   public void onInitializeClient() {
      HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, Breathless.id("everflame_pulse"), EverflameClient::render);
   }
}

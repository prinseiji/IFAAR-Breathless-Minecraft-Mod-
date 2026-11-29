package com.kodari.breathless.client;

import com.kodari.breathless.Breathless;
import com.kodari.breathless.TagTooltipData;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;

/**
 * The tag row under an item's name: letters fade in one after another, then wave very slightly (one pixel, slowly) while the colour drifts.
 * A thin rule grows under it. Elijah's sword also gets its name here, bigger, drawn over the blank first line.
 * Nothing here flashes: everything is smooth and slow.
 */
public class TagTooltipComponent implements ClientTooltipComponent {
   private static final FontDescription VCR = new FontDescription.Resource(Breathless.id("vcr"));
   private static final FontDescription VCR_BIG = new FontDescription.Resource(Breathless.id("vcr_big"));
   private static final int BACK = 0x0A1620;

   private static long lastSeen;
   private static long openedAt;
   private static String lastKey = "";

   private final TagTooltipData data;

   public TagTooltipComponent(TagTooltipData data) {
      this.data = data;
   }

   /** 0..1 over the first second after the tooltip opens (restarts for another item or a fresh hover). */
   private float open() {
      long now = System.currentTimeMillis();
      String key = data.text() + data.name();
      if (now - lastSeen > 250 || !key.equals(lastKey)) {
         openedAt = now;
      }
      lastSeen = now;
      lastKey = key;
      return Math.min(1.0F, (now - openedAt) / 1000.0F);
   }

   private static int mix(int a, int b, double t) {
      int r = (int) (((a >> 16) & 255) + (((b >> 16) & 255) - ((a >> 16) & 255)) * t);
      int g = (int) (((a >> 8) & 255) + (((b >> 8) & 255) - ((a >> 8) & 255)) * t);
      int bl = (int) ((a & 255) + ((b & 255) - (a & 255)) * t);
      return (r << 16) | (g << 8) | bl;
   }

   private static Component glyph(String ch, FontDescription font) {
      return Component.literal(ch).withStyle(Style.EMPTY.withFont(font));
   }

   private static int width(Font font, String text, FontDescription fd) {
      int w = 0;
      for (int i = 0; i < text.length(); i++) {
         w += font.width(glyph(String.valueOf(text.charAt(i)), fd)) + 1;
      }
      return w;
   }

   /** Draws the text letter by letter (fade in, tiny wave, drifting colour). Returns its width. */
   private int draw(GuiGraphicsExtractor g, Font font, String text, FontDescription fd, int x, int y, float open, boolean wave) {
      double time = System.currentTimeMillis() / 700.0;
      int cx = x;
      for (int i = 0; i < text.length(); i++) {
         String ch = String.valueOf(text.charAt(i));
         Component c = glyph(ch, fd);
         double t = 0.5 + 0.5 * Math.sin(time - i * 0.45);
         float alpha = Math.max(0.0F, Math.min(1.0F, open * (text.length() + 5) - i));
         int rgb = mix(BACK, mix(data.colourA(), data.colourB(), t), 0.35 + 0.65 * alpha);
         int dy = wave && open >= 1.0F ? (int) Math.round(Math.sin(System.currentTimeMillis() / 450.0 - i * 0.6)) : 0;
         if (alpha > 0.02F && !ch.equals(" ")) {
            g.text(font, c, cx, y + dy, (Math.max(5, (int) (alpha * 255.0F)) << 24) | rgb);
         }
         cx += font.width(c) + 1;
      }
      return cx - x;
   }

   public int getHeight(Font font) {
      return 12;
   }

   public int getWidth(Font font) {
      int w = width(font, data.text(), VCR);
      return data.bigName() ? Math.max(w, width(font, data.name(), VCR_BIG)) : w;
   }

   /** Same drawing under the older method name, in case this version still calls it that. */
   public void renderImage(Font font, int x, int y, int width, int height, GuiGraphicsExtractor g) {
      this.extractImage(font, x, y, width, height, g);
   }

   public void extractImage(Font font, int x, int y, int width, int height, GuiGraphicsExtractor g) {
      float open = open();
      if (data.bigName()) {
         // The first line of the tooltip is left blank for the sword; the big name goes over it.
         draw(g, font, data.name(), VCR_BIG, x, y - 12, open, false);
      }
      int w = draw(g, font, data.text(), VCR, x, y, open, true);
      // The rule under the tag grows out to the full width, fading as it goes.
      float k = Math.min(1.0F, open * 1.5F);
      int total = Math.max(w, getWidth(font));
      int len = Math.round(total * (1.0F - (1.0F - k) * (1.0F - k)));
      int segments = 12;
      for (int s = 0; s < segments; s++) {
         int a = x + len * s / segments;
         int b = x + len * (s + 1) / segments;
         if (b > a) {
            int al = Math.max(5, (int) (140.0F * (1.0F - (float) s / segments)));
            g.fill(a, y + 10, b, y + 11, (al << 24) | mix(data.colourA(), data.colourB(), 0.5));
         }
      }
   }
}

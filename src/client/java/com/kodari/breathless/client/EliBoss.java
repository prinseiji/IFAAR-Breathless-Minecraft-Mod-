package com.kodari.breathless.client;

import com.kodari.breathless.Breathless;
import com.kodari.breathless.ModSounds;
import com.kodari.breathless.Tuning;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.resources.Identifier;

/**
 * Elijah's fight on the client: phase one music, the phase two theme (it starts at its 22 second mark, then repeats from the start),
 * and the boss bar that shows in phase two only. Everything stops when the server stops sending updates for 3 seconds.
 */
final class EliBoss {
   private EliBoss() {
   }

   private static final Identifier BAR = Breathless.id("textures/gui/eli_bar.png");
   private static final Identifier BAR_LEGACY = Breathless.id("textures/gui/eli_bar_legacy.png");
   /** True when the server says this is the Legacy (unnerfed) fight. */
   private static boolean legacy;
   private static final int BAR_W = 117;
   private static final int BAR_H = 37;
   /** The hollow rail inside the picture that the health fills (pixels inside the texture). */
   private static final int RAIL_X = 25;
   private static final int RAIL_W = 65;
   private static final int RAIL_Y = 20;
   private static final int RAIL_H = 6;

   /** Phase three clock: the loading-window picture (542 x 83) drawn at 140 x 21, and its dotted track in drawn pixels. */
   private static final Identifier TIMER_BAR = Breathless.id("textures/gui/hard_timer_bar.png");
   private static final int TIMER_W = 116;
   private static final int TIMER_H = 18;
   private static final int TRACK_X = 13;
   private static final int TRACK_W = 100;
   private static final int TRACK_Y = 9;
   private static final int TRACK_H = 3;

   private static int phase;
   /** Hard fight: its own three themes, and the clock of the last phase (ticks left, -1 = none). */
   private static boolean hard;
   private static int timer = -1;
   private static float health = 1.0F;
   private static int silent;
   /** A music track that can be faded out. */
   private static final class Track extends AbstractTickableSoundInstance {
      private boolean fading;

      Track(SoundEvent event) {
         super(event, SoundSource.MUSIC, RandomSource.create());
         this.attenuation = SoundInstance.Attenuation.NONE;
         this.relative = true;
         this.volume = 1.0F;
      }

      void fade() {
         this.fading = true;
      }

      @Override
      public void tick() {
         if (this.fading) {
            this.volume -= 0.04F;
            if (this.volume <= 0.0F) {
               this.stop();
            }
         }
      }
   }

   private static Track playing;
   private static int playingSince;
   private static boolean intro;
   private static int ticks;

   /** code: 1 or 2 on a normal fight, 11 / 12 / 13 on Hard (Elijah, SLOTH, adrenaline). */
   static void ping(int code, float newHealth, int newTimer) {
      Minecraft mc = Minecraft.getInstance();
      silent = 0;
      health = newHealth;
      timer = newTimer;
      if (code == 0) {
         fadeOut();
         return;
      }
      // +20 marks the Legacy fight.
      legacy = code >= 20;
      if (legacy) {
         code -= 20;
      }
      boolean newHard = code >= 10;
      int newPhase = newHard ? code - 10 : code;
      if (newPhase != phase || newHard != hard) {
         if (newPhase == 2 && phase == 1) {
            popFlash = 16;
         }
         stop(mc);
         phase = newPhase;
         hard = newHard;
         intro = newPhase == 2 && !newHard;
         start(mc);
      }
   }

   private static void start(Minecraft mc) {
      if (phase == 0) {
         return;
      }
      if (hard) {
         playing = new Track(phase == 1 ? ModSounds.HARD_MUSIC_1 : (phase == 2 ? ModSounds.HARD_MUSIC_2 : ModSounds.HARD_MUSIC_3));
      } else {
         playing = new Track(phase == 2 ? (intro ? ModSounds.ELI_TENEBRE_START : ModSounds.ELI_TENEBRE) : ModSounds.ELI_PHASE_ONE);
      }
      mc.getSoundManager().play(playing);
      playingSince = ticks;
   }

   /** The fight is over: the music fades out over about a second instead of cutting off. */
   private static void fadeOut() {
      if (playing != null) {
         playing.fade();
      }
      playing = null;
      phase = 0;
      hard = false;
      timer = -1;
   }

   private static void stop(Minecraft mc) {
      if (playing != null) {
         mc.getSoundManager().stop(playing);
      }
      playing = null;
      phase = 0;
      hard = false;
      timer = -1;
   }

   /** Vanilla background music stays off while the boss theme plays (and for a few seconds after, so it does not cut in during the fade). */
   private static int hush;

   static void silenceVanilla(Minecraft mc) {
      if (phase != 0) {
         hush = 100;
      }
      if (hush > 0) {
         hush--;
         mc.getMusicManager().stopPlaying();
      }
   }

   static void tick(Minecraft mc) {
      if (warnLeft > 0) {
         warnLeft--;
      }
      silenceVanilla(mc);
      ticks++;
      p2ticks = phase >= 2 ? p2ticks + 1 : 0;
      if (timer > 0) {
         timer--;
      }
      if (captionLeft > 0) {
         captionLeft--;
      }
      if (popFlash > 0) {
         popFlash--;
      }
      fxTicks++;
      barAlpha = Math.max(0.0F, Math.min(1.0F, barAlpha + (phase >= 2 ? 0.05F : -0.04F)));
      if (flash > 0) {
         flash--;
      }
      if (phase == 0) {
         return;
      }
      if (++silent > 60) {
         fadeOut();
         return;
      }
      // When a track ends the next one starts: the phase one song repeats, the phase two theme repeats from the start after the first 22-second-in run.
      if (playing != null && ticks - playingSince > 10 && !mc.getSoundManager().isActive(playing)) {
         intro = false;
         start(mc);
      }
   }

   /** Ticks since phase two began (the caption colour drains to black and white over the first 10 seconds). */
   private static int p2ticks;
   private static String caption;
   private static int captionLeft;
   private static int captionTotal;

   /** True for the plain caption (white with a black outline, no cyan): SLOTH's lines. The server marks them with a leading \u0001. */
   private static boolean plainCaption;
   /** True for the sculk caption (sculk blue, shaking): "Fix your Mistake at ...". The server marks it with a leading \u0002. */
   private static boolean sculkCaption;

   static void caption(String text, int ticks) {
      sculkCaption = text.startsWith("\u0002");
      plainCaption = sculkCaption || text.startsWith("\u0001");
      if (plainCaption) {
         text = text.substring(1);
      }
      caption = text;
      captionLeft = ticks;
      captionTotal = ticks;
   }

   private static int lerpColor(int from, int to, float t) {
      int r = Math.round(((from >> 16) & 255) + (((to >> 16) & 255) - ((from >> 16) & 255)) * t);
      int gr = Math.round(((from >> 8) & 255) + (((to >> 8) & 255) - ((from >> 8) & 255)) * t);
      int b = Math.round((from & 255) + ((to & 255) - (from & 255)) * t);
      return (r << 16) | (gr << 8) | b;
   }

   /** Elijah's lines as on-screen text: dark cyan and shaking with rage, draining to black and white as his phase two health runs down. */
   private static void renderCaption(GuiGraphicsExtractor g) {
      if (caption == null || captionLeft <= 0) {
         return;
      }
      Minecraft mc = Minecraft.getInstance();
      int age = captionTotal - captionLeft;
      if (age < 4 && age % 2 == 1) {
         return;
      }
      float fade = Math.min(1.0F, captionLeft / 10.0F);
      float progress = plainCaption ? 1.0F : Math.min(1.0F, p2ticks / 200.0F);
      int rgb = sculkCaption ? 0x1496AD : lerpColor(0x0F9F98, 0xFFFFFF, progress);
      int al = Math.round(fade * 255.0F);
      int color = (al << 24) | rgb;
      int outline = al << 24;
      int jitter = 1 + Math.round(progress);
      int total = mc.font.width(caption);
      int x = (g.guiWidth() - total) / 2;
      int y = g.guiHeight() - 78;
      int cx = x;
      for (int i = 0; i < caption.length(); i++) {
         String ch = String.valueOf(caption.charAt(i));
         // The sculk caption shakes as one piece (every letter moves the same way), so it stays readable.
         int jx = sculkCaption ? Math.floorMod(ticks * 7, 3) - 1 : Math.floorMod(ticks * 7 + i * 13, 2 * jitter + 1) - jitter;
         int jy = sculkCaption ? Math.floorMod(ticks * 11, 3) - 1 : Math.floorMod(ticks * 11 + i * 5, 2 * jitter + 1) - jitter;
         int px = cx + jx;
         int py = y + jy;
         g.text(mc.font, ch, px - 1, py, outline);
         g.text(mc.font, ch, px + 1, py, outline);
         g.text(mc.font, ch, px, py - 1, outline);
         g.text(mc.font, ch, px, py + 1, outline);
         g.text(mc.font, ch, px, py, color);
         cx += mc.font.width(ch);
      }
   }

   private static int flash;
   /** The totem pop flash (dark cyan), ticks left. */
   private static int popFlash;
   private static int fxTicks;
   /** Boss bar fade: 0 hidden .. 1 fully shown. It rises while phase two is on and falls after. */
   private static float barAlpha;

   static void parry() {
      flash = 8;
   }

   static void render(GuiGraphicsExtractor g, DeltaTracker tracker) {
      renderCaption(g);
      if (flash > 0) {
         g.fill(0, 0, g.guiWidth(), g.guiHeight(), ((Math.min(255, flash * 30)) << 24) | 0xFFFFFF);
      }
      if (popFlash > 0) {
         // Quick: up in 3 ticks, then fading out.
         float t = popFlash > 13 ? (16 - popFlash) / 3.0F : popFlash / 13.0F;
         g.fill(0, 0, g.guiWidth(), g.guiHeight(), (Math.round(t * 150.0F) << 24) | 0x0F7F7A);
      }
      if (barAlpha > 0.0F) {
         edgeVeins(g);
      }
      if (barAlpha <= 0.0F) {
         return;
      }
      int al = Math.round(barAlpha * 255.0F);
      int x = (g.guiWidth() - BAR_W) / 2;
      int y = 1;
      g.fill(x + RAIL_X, y + RAIL_Y, x + RAIL_X + RAIL_W, y + RAIL_Y + RAIL_H, (Math.round(barAlpha * 200.0F) << 24) | 0x303030);
      int fill = Math.round(RAIL_W * Math.max(0.0F, Math.min(1.0F, health)));
      if (fill > 0) {
         int fx = x + RAIL_X;
         int fy = y + RAIL_Y;
         g.fill(fx, fy, fx + fill, fy + RAIL_H, (al << 24) | 0xFFFFFF);
      }
      g.blit(RenderPipelines.GUI_TEXTURED, legacy ? BAR_LEGACY : BAR, x, y, 0.0F, 0.0F, BAR_W, BAR_H, 233, 73, 233, 73, (al << 24) | 0xFFFFFF);
      if (legacy) {
         // A small pale red tag under the bar, in the VCR font: no flashing, it only fades with the bar.
         Minecraft lm = Minecraft.getInstance();
         Component tag = Component.literal("LEGACY").withStyle(Style.EMPTY.withFont(new FontDescription.Resource(Breathless.id("vcr"))));
         g.text(lm.font, tag, (g.guiWidth() - lm.font.width(tag)) / 2, y + BAR_H + 1, (al << 24) | 0xE86A6A);
      }
      if (hard && phase == 3 && timer >= 0) {
         // Phase three: the clock, drawn as a loading window that fills up as the time runs out.
         Minecraft mc = Minecraft.getInstance();
         float frac = Math.max(0.0F, Math.min(1.0F, timer / (float)Tuning.HARD_TIMER_TICKS));
         boolean urgent = timer < 200 && (fxTicks / 3) % 2 == 0;
         int by = y + BAR_H + 2;
         int tx = (g.guiWidth() - TIMER_W) / 2;
         g.blit(RenderPipelines.GUI_TEXTURED, TIMER_BAR, tx, by, 0.0F, 0.0F, TIMER_W, TIMER_H, 542, 83, 542, 83, 0xFFFFFFFF);
         // The dotted track inside the window is filled from the left as the nuke gets closer (1 - frac).
         int fillW = Math.round(TRACK_W * (1.0F - frac));
         if (fillW > 0) {
            g.fill(tx + TRACK_X, by + TRACK_Y, tx + TRACK_X + fillW, by + TRACK_Y + TRACK_H, urgent ? 0xFFFFFFFF : 0xFF800000);
         }
         String text = String.format("%.1f", timer / 20.0F);
         // The numbers use the VCR font; the plain Minecraft font is used if it fails to load.
         Component number = Component.literal(text).withStyle(Style.EMPTY.withFont(new FontDescription.Resource(Breathless.id("vcr"))));
         g.text(mc.font, number, (g.guiWidth() - mc.font.width(number)) / 2, by + TIMER_H + 3, urgent ? 0xFFFFFFFF : 0xFFE02020);
      }
   }

   /** Ticks left of the red "!" above the hotbar (a heavy hit or a stun slam is coming). */
   private static int warnLeft;

   static void warn() {
      warnLeft = 22;
   }

   /** The big red "!" in the VCR font above the hotbar. It does not flash: it stays solid and fades out at the end. */
   static void renderWarn(GuiGraphicsExtractor g, DeltaTracker tracker) {
      if (warnLeft <= 0) {
         return;
      }
      Minecraft mc = Minecraft.getInstance();
      int al = Math.round(255.0F * Math.min(1.0F, warnLeft / 6.0F));
      Component bang = Component.literal("!").withStyle(Style.EMPTY.withFont(new FontDescription.Resource(Breathless.id("vcr_big"))));
      float k = 5.0F;
      float x = g.guiWidth() / 2.0F - mc.font.width(bang) * k / 2.0F;
      float y = g.guiHeight() - 40.0F - 9.0F * k;
      g.pose().pushMatrix();
      g.pose().translate(x, y);
      g.pose().scale(k, k);
      g.text(mc.font, bang, 0, 0, (al << 24) | 0xE01818);
      g.pose().popMatrix();
   }

   /** Phase two: a shadow along the screen edges that pulses slowly. Only the strength changes, nothing moves. */
   private static void edgeVeins(GuiGraphicsExtractor g) {
      int w = g.guiWidth();
      int h = g.guiHeight();
      float pulse = 0.5F + 0.5F * (float)Math.sin(fxTicks * 0.1F);
      float a = barAlpha * (0.45F + 0.55F * pulse);
      // shadow along the edges
      for (int i = 0; i < 16; i++) {
         int al = Math.round(Math.min(1.0F, a * (1.0F - i / 16.0F) * 1.2F) * 200.0F);
         int c = al << 24;
         g.fill(0, i * 4, w, i * 4 + 4, c);
         g.fill(0, h - i * 4 - 4, w, h - i * 4, c);
         g.fill(i * 4, 0, i * 4 + 4, h, c);
         g.fill(w - i * 4 - 4, 0, w - i * 4, h, c);
      }
   }
}

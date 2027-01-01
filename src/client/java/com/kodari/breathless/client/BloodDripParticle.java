package com.kodari.breathless.client;

import net.fabricmc.fabric.api.client.particle.v1.FabricSpriteSet;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.RandomSource;

/** A drop of blood from a bleeding (Hemorrhage) mob: falls with gravity, shrinks a little at the end. The picture is one of three dots. */
final class BloodDripParticle extends SingleQuadParticle {
   private final float startSize;

   private BloodDripParticle(ClientLevel level, double x, double y, double z, TextureAtlasSprite sprite) {
      super(level, x, y, z, sprite);
      this.hasPhysics = true;
      this.gravity = 0.9F;
      this.friction = 0.92F;
      this.xd = (this.random.nextDouble() - 0.5D) * 0.02D;
      this.yd = 0.0D;
      this.zd = (this.random.nextDouble() - 0.5D) * 0.02D;
      this.startSize = 0.09F + this.random.nextFloat() * 0.06F;
      this.quadSize = this.startSize;
      this.lifetime = 24 + this.random.nextInt(14);
   }

   @Override
   public SingleQuadParticle.Layer getLayer() {
      return SingleQuadParticle.Layer.TRANSLUCENT;
   }

   @Override
   public void tick() {
      super.tick();
      if (this.onGround) {
         // It lands and is gone.
         this.remove();
         return;
      }
      float left = 1.0F - (float)this.age / (float)this.lifetime;
      this.quadSize = this.startSize * Math.max(0.5F, left);
   }

   static final class Provider implements ParticleProvider<SimpleParticleType> {
      private final FabricSpriteSet sprites;

      Provider(FabricSpriteSet sprites) {
         this.sprites = sprites;
      }

      @Override
      public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double xd, double yd, double zd, RandomSource random) {
         BloodDripParticle p = new BloodDripParticle(level, x, y, z, this.sprites.get(random));
         if (xd != 0.0D || yd != 0.0D || zd != 0.0D) {
            p.xd = xd;
            p.yd = yd;
            p.zd = zd;
         }
         return p;
      }
   }
}

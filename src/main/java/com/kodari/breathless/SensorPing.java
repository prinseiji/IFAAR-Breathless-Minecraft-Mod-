package com.kodari.breathless;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.VibrationParticleOption;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.gameevent.EntityPositionSource;
import net.minecraft.world.phys.Vec3;

/** The sign that a sculk creature heard a sensor: the same travelling vibration particle a sensor sends a Warden, from the sensor to the listener (one block per tick, like the vanilla one). */
public final class SensorPing {
   private SensorPing() {
   }

   public static void ping(ServerLevel level, BlockPos sensor, Entity listener) {
      Vec3 from = Vec3.atCenterOf(sensor);
      int travel = Math.max(1, Mth.floor(from.distanceTo(listener.position())));
      level.sendParticles(new VibrationParticleOption(new EntityPositionSource(listener, listener.getEyeHeight()), travel), from.x, from.y, from.z, 1, 0.0, 0.0, 0.0, 0.0);
   }
}

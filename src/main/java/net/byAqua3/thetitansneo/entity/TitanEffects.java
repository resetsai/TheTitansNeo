package net.byAqua3.thetitansneo.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

public final class TitanEffects {
	private TitanEffects() {
	}

	public static Vec3 centerOffset(Entity from, Entity to) {
		return new Vec3(to.getX() - from.getX(), to.getY(0.5D) - from.getY(0.5D), to.getZ() - from.getZ());
	}

	static double trailFraction(int index, int count) {
		// A single particle sits at the start of the trail.
		return count <= 1 ? 0.0D : (double) index / (count - 1);
	}

	public static void fireworkTrail(Entity from, Entity to, double height, float density, double lift) {
		if (!from.level().isClientSide()) {
			return;
		}
		int count = (int) (from.distanceTo(to) * density);
		Vec3 offset = centerOffset(from, to);
		Vec3 velocity = to.getDeltaMovement();
		for (int i = 0; i < count; i++) {
			double t = trailFraction(i, count);
			from.level().addParticle(ParticleTypes.FIREWORK, from.getX() + offset.x * t,
					from.getY() + height + offset.y * t, from.getZ() + offset.z * t,
					velocity.x, velocity.y + lift, velocity.z);
		}
	}
}

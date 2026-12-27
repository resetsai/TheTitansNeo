package net.byAqua3.thetitansneo.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class TitanEffectsTest {
	@Test
	void oneParticleHasAFinitePosition() {
		assertEquals(0.0D, TitanEffects.trailFraction(0, (int) (0.75F * 2.0F)));
		assertEquals(0.0D, TitanEffects.trailFraction(0, (int) 1.5F));
	}

	@Test
	void trailIncludesBothEndpoints() {
		assertEquals(0.0D, TitanEffects.trailFraction(0, 3));
		assertEquals(0.5D, TitanEffects.trailFraction(1, 3));
		assertEquals(1.0D, TitanEffects.trailFraction(2, 3));
	}
}

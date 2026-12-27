package net.byAqua3.thetitansneo.entity.titan;

import static org.junit.jupiter.api.Assertions.*;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

import org.junit.jupiter.api.Test;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.world.phys.Vec3;

class TitanStateTest {
	@Test
	void namesSurviveBinaryNbtRoundTrip() throws IOException {
		CompoundTag tag = new CompoundTag();
		tag.putString("SpiritName", "entity.thetitansneo.witherzilla");
		tag.putString("PartName", "leftleg");
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		NbtIo.write(tag, new DataOutputStream(bytes));
		CompoundTag loaded = NbtIo.read(new DataInputStream(new ByteArrayInputStream(bytes.toByteArray())));

		assertTrue(EntityTitanSpirit.isWitherzilla(loaded.getString("SpiritName")));
		assertFalse(EntityTitanSpirit.isWitherzilla("entity.thetitansneo.zombie_titan"));
		assertTrue(EntityTitanPart.isLegName(loaded.getString("PartName")));
		for (String name : new String[] { "rightleg", "leg1", "leg2", "leg3", "leg4" }) {
			assertTrue(EntityTitanPart.isLegName(new String(name)));
		}
		assertFalse(EntityTitanPart.isLegName("head"));
	}

	@Test
	void overlappingCentersHaveNoPull() {
		assertEquals(Vec3.ZERO, EntityTitanSpirit.pullVelocity(Vec3.ZERO, false));
	}

	@Test
	void normalPullPreservesDirectionAndCrouchingReduction() {
		Vec3 direction = new Vec3(3, 0, -4);
		Vec3 normal = EntityTitanSpirit.pullVelocity(direction, false);
		assertEquals(0.096D, normal.x, 1.0E-9D);
		assertEquals(-0.128D, normal.z, 1.0E-9D);
		assertEquals(0.04D, EntityTitanSpirit.pullVelocity(direction, true).length(), 1.0E-9D);
	}
}

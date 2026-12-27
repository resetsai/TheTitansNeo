package net.byAqua3.thetitansneo.bossbar;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

import io.netty.buffer.Unpooled;
import net.byAqua3.thetitansneo.network.TitanBarSettings;
import net.byAqua3.thetitansneo.network.TitanBarSettings.Color;
import net.byAqua3.thetitansneo.network.TitanBarSettings.Overlay;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.BossEvent.BossBarColor;
import net.minecraft.world.BossEvent.BossBarOverlay;
import net.minecraft.world.phys.AABB;

class TitanBarTest {
	@Test
	void settingsRoundTripAndMatchVanillaStyles() {
		assertEquals(1, roundTrip(TitanBarSettings.DISABLED));
		for (Color color : Color.values()) {
			assertEquals(color == Color.AUTO ? BossBarColor.PURPLE : BossBarColor.valueOf(color.name()),
					color.resolve(BossBarColor.PURPLE));
			for (Overlay overlay : Overlay.values()) {
				assertEquals(BossBarOverlay.valueOf(overlay.name()), overlay.style);
				assertTrue(roundTrip(new TitanBarSettings(true, 0, color, overlay, false)) <= 6);
				assertTrue(roundTrip(new TitanBarSettings(true, 1024, color, overlay, true)) <= 6);
			}
		}
	}

	private int roundTrip(TitanBarSettings settings) {
		FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
		try {
			TitanBarSettings.CODEC.encode(buf, settings);
			int length = buf.readableBytes();
			assertEquals(settings, TitanBarSettings.CODEC.decode(buf));
			assertFalse(buf.isReadable());
			return length;
		} finally {
			buf.release();
		}
	}

	@Test
	void rejectsOutOfBoundsRangeOnDecode() {
		for (int range : new int[] { -1, 1025, Integer.MAX_VALUE }) {
			FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
			try {
				buf.writeBoolean(true).writeVarInt(range).writeEnum(Color.AUTO).writeEnum(Overlay.PROGRESS).writeBoolean(false);
				assertThrows(IllegalArgumentException.class, () -> TitanBarSettings.CODEC.decode(buf));
			} finally {
				buf.release();
			}
		}
	}

	@Test
	void numbersStayCompactForTitanHealth() {
		assertEquals("0", TitanBarState.compact(0));
		assertEquals("123", TitanBarState.compact(123));
		assertEquals("12.5K", TitanBarState.compact(12_500));
		assertEquals("1M", TitanBarState.compact(TitanBarState.roundedHealth(999_999)));
		assertEquals("19.9M", TitanBarState.compact(TitanBarState.roundedHealth(19_938_100)));
		assertEquals(TitanBarState.roundedHealth(20_000_000), TitanBarState.roundedHealth(19_999_994));
		assertEquals("20M", TitanBarState.compact(20_000_000));
	}

	@Test
	void rangeMatchesInflatedPlayerBoxAtEdgesAndInsideLargeTitans() {
		AABB player = new AABB(-0.3, 0, -0.3, 0.3, 1.8, 0.3);
		for (int range : new int[] { 0, 1, 256, 1024 }) {
			for (double x : new double[] { -1300, -256, 0, 1, range + 0.3, range + 0.2, 1024 }) {
				AABB titan = new AABB(x, -420, -64, x + 128, 28, 64);
				assertEquals(player.inflate(range).intersects(titan), TitanBarState.inRange(player, titan, range));
			}
		}
	}
}

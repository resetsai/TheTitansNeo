package net.byAqua3.thetitansneo.network;

import net.byAqua3.thetitansneo.TheTitansNeo;
import net.byAqua3.thetitansneo.bossbar.ServerTitanBossBars;
import net.byAqua3.thetitansneo.event.TheTitansBossBarEvent;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent.BossBarColor;
import net.minecraft.world.BossEvent.BossBarOverlay;
import net.neoforged.neoforge.common.TranslatableEnum;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record TitanBarSettings(boolean enabled, int range, Color color, Overlay overlay, boolean showHealth) implements CustomPacketPayload {
	public static final int MAX_RANGE = 1024;
	public static final TitanBarSettings DISABLED = new TitanBarSettings(false, 0, Color.AUTO, Overlay.PROGRESS, false);
	public static final Type<TitanBarSettings> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(TheTitansNeo.MODID, "boss_bar"));
	public static final StreamCodec<FriendlyByteBuf, TitanBarSettings> CODEC = StreamCodec.ofMember(TitanBarSettings::write, TitanBarSettings::read);

	private interface Choice extends TranslatableEnum {
		String name();

		@Override
		default Component getTranslatedName() {
			return Component.translatable("thetitansneo.configuration.titanBossBar." + name());
		}
	}

	public enum Mode implements Choice {
		CUSTOM, VANILLA, OFF
	}

	public enum Color implements Choice {
		AUTO, PINK, BLUE, RED, GREEN, YELLOW, PURPLE, WHITE;

		private final BossBarColor fixed = name().equals("AUTO") ? null : BossBarColor.valueOf(name());

		public BossBarColor resolve(BossBarColor automatic) {
			return this == AUTO ? automatic : fixed;
		}
	}

	public enum Overlay implements Choice {
		PROGRESS, NOTCHED_6, NOTCHED_10, NOTCHED_12, NOTCHED_20;

		public final BossBarOverlay style = BossBarOverlay.valueOf(name());
	}

	public TitanBarSettings {
		if (range < 0 || range > MAX_RANGE) {
			throw new IllegalArgumentException("Invalid titan boss bar range: " + range);
		}
	}

	@Override
	public Type<TitanBarSettings> type() {
		return TYPE;
	}

	private void write(FriendlyByteBuf buf) {
		buf.writeBoolean(enabled);
		if (enabled) {
			buf.writeVarInt(range);
			buf.writeEnum(color);
			buf.writeEnum(overlay);
			buf.writeBoolean(showHealth);
		}
	}

	private static TitanBarSettings read(FriendlyByteBuf buf) {
		return buf.readBoolean() ? new TitanBarSettings(true, buf.readVarInt(), buf.readEnum(Color.class),
				buf.readEnum(Overlay.class), buf.readBoolean()) : DISABLED;
	}

	public boolean sameStyle(TitanBarSettings other) {
		return color == other.color && overlay == other.overlay && showHealth == other.showHealth;
	}

	public static void handle(TitanBarSettings settings, IPayloadContext context) {
		if (context.player() instanceof ServerPlayer player) {
			ServerTitanBossBars.INSTANCE.configure(player, settings);
			if (!settings.enabled) {
				// Ordered after vanilla REMOVE packets, even when switching modes rapidly.
				context.reply(DISABLED);
			}
		} else if (!settings.enabled) {
			TheTitansBossBarEvent.INSTANCE.onBarsRemoved(context.connection());
		}
	}
}

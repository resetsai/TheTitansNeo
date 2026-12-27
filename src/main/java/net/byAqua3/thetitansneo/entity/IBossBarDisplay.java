package net.byAqua3.thetitansneo.entity;

import net.minecraft.resources.ResourceLocation;

public interface IBossBarDisplay {
	ResourceLocation getBossBarTexture();

	default int getBossBarNameColor() {
		return 0xFFFFFF;
	}

	default int getBossBarHealthColor() {
		return 0xFFFFFF;
	}

	default int getBossBarWidth() {
		return 185;
	}

	int getBossBarHeight();

	default int getBossBarInterval() {
		return 5;
	}

	default int getBossBarVOffset() {
		return 0;
	}

	default int getBossBarVHeight() {
		return 0;
	}

	default int getBossBarTextOffset() {
		return 7;
	}
}

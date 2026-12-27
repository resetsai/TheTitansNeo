package net.byAqua3.thetitansneo.event;

import net.byAqua3.thetitansneo.bossbar.TitanBarState;
import net.byAqua3.thetitansneo.entity.IBossBarDisplay;
import net.byAqua3.thetitansneo.entity.titan.EntityTitan;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;

final class CustomTitanBar extends TitanBarState {
	private final IBossBarDisplay display;
	private ResourceLocation texture;
	private String numbers;
	private float trail;
	private boolean shown;

	CustomTitanBar(EntityTitan titan, IBossBarDisplay display) {
		super(titan);
		this.display = display;
	}

	boolean belongsTo(EntityTitan entity) {
		return entity == titan;
	}

	void hide() {
		shown = false;
	}

	void update(AABB player, int range, boolean animated) {
		if (!visible() || !inRange(player, titan.getBoundingBox(), range)) {
			hide();
			return;
		}
		float previous = health;
		float previousMax = maximum;
		if (refresh()) {
			texture = display.getBossBarTexture();
		}
		if (numbers == null || previous != health || previousMax != maximum) {
			numbers = Math.round(health) + "/" + Math.round(maximum);
		}
		if (!shown || !animated || trail <= health) {
			trail = health;
		} else {
			trail = Math.min(trail, maximum);
			trail = Math.max(health, trail - Math.max(0.1F, (trail - health) * 0.1F));
		}
		shown = texture != null;
	}

	int draw(GuiGraphics graphics, Font font, int y) {
		if (!shown) {
			return y;
		}
		int width = display.getBossBarWidth();
		int height = display.getBossBarHeight();
		int x = (graphics.guiWidth() - width) / 2;
		int offset = height + display.getBossBarVOffset();
		int fillHeight = height + display.getBossBarVHeight();
		int fill = (int) (progress() * width);
		graphics.blit(texture, x, y, 0, 0, width, height);
		if (trail > health && maximum > 0) {
			graphics.blit(texture, x, y, 0, offset * 2, (int) (trail / maximum * width), fillHeight);
		}
		if (fill > 0) {
			graphics.blit(texture, x, y, 0, offset, fill, fillHeight);
		}
		int textY = y + height - display.getBossBarTextOffset();
		int center = x + width / 2 + 1;
		graphics.drawString(font, name, center - font.width(name) / 2, textY, display.getBossBarNameColor());
		graphics.drawString(font, numbers, center - font.width(numbers) / 2, textY + 10, display.getBossBarHealthColor());
		return y + height + display.getBossBarInterval() + 12;
	}
}

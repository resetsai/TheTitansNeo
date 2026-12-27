package net.byAqua3.thetitansneo.event;

import net.byAqua3.thetitansneo.bossbar.TitanBarState;
import net.byAqua3.thetitansneo.entity.IBossBarDisplay;
import net.byAqua3.thetitansneo.entity.titan.EntityTitan;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.locale.Language;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;

final class CustomTitanBar extends TitanBarState {
	private final IBossBarDisplay display;
	private ResourceLocation texture;
	private String numbers;
	private Language language;
	private int nameHalfWidth;
	private int healthHalfWidth;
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

	boolean update(AABB player, int range, boolean animated, Font font) {
		if (!visible() || !inRange(player, titan.getBoundingBox(), range)) {
			hide();
			return false;
		}
		float previous = health;
		float previousMax = maximum;
		boolean changed = refresh();
		boolean reloaded = language != Language.getInstance();
		if (changed) {
			texture = display.getBossBarTexture();
		}
		if (changed || reloaded) {
			nameHalfWidth = font.width(name) / 2;
		}
		if (numbers == null || reloaded || previous != health || previousMax != maximum) {
			numbers = Math.round((double) health) + "/" + Math.round((double) maximum);
			healthHalfWidth = font.width(numbers) / 2;
		}
		language = Language.getInstance();
		if (!shown || !animated || trail <= health) {
			trail = health;
		} else {
			trail = Math.min(trail, maximum);
			float step = Math.max(Math.ulp(trail), Math.max(0.1F, (trail - health) * 0.1F));
			trail = Math.max(health, trail - step);
		}
		shown = texture != null;
		return shown;
	}

	int draw(GuiGraphics graphics, Font font, int y) {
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
		graphics.drawString(font, name, center - nameHalfWidth, textY, display.getBossBarNameColor());
		graphics.drawString(font, numbers, center - healthHalfWidth, textY + 10, display.getBossBarHealthColor());
		return y + height + display.getBossBarInterval() + 12;
	}
}

package net.byAqua3.thetitansneo.bossbar;

import net.byAqua3.thetitansneo.entity.titan.EntityBlazeTitan;
import net.byAqua3.thetitansneo.entity.titan.EntityCreeperTitan;
import net.byAqua3.thetitansneo.entity.titan.EntityEnderColossus;
import net.byAqua3.thetitansneo.entity.titan.EntityIronGolemTitan;
import net.byAqua3.thetitansneo.entity.titan.EntityMagmaCubeTitan;
import net.byAqua3.thetitansneo.entity.titan.EntityOmegafish;
import net.byAqua3.thetitansneo.entity.titan.EntitySkeletonTitan;
import net.byAqua3.thetitansneo.entity.titan.EntitySlimeTitan;
import net.byAqua3.thetitansneo.entity.titan.EntitySpiderTitan;
import net.byAqua3.thetitansneo.entity.titan.EntityTitan;
import net.byAqua3.thetitansneo.entity.titan.EntityWitherzilla;
import net.byAqua3.thetitansneo.entity.titan.EntityZombieTitan;
import net.byAqua3.thetitansneo.entity.titan.EntityZombifiedPiglinTitan;
import net.minecraft.network.chat.Component;
import net.minecraft.world.BossEvent.BossBarColor;
import net.minecraft.world.phys.AABB;

/** Shared display state. Refresh once per visible titan, never per frame or per viewer. */
public class TitanBarState {
	protected final EntityTitan titan;
	protected Component name;
	protected float health;
	protected float maximum;
	protected int revision;
	private Component customName;
	private Component numericName;
	private long shownHealth;
	private long shownMaximum;
	private int variant = -1;

	protected TitanBarState(EntityTitan titan) {
		this.titan = titan;
	}

	// Preserve the original inflated player box, including intersections with very large titans.
	public static boolean inRange(AABB player, AABB boss, int range) {
		return player.maxX + range > boss.minX && player.minX - range < boss.maxX
				&& player.maxY + range > boss.minY && player.minY - range < boss.maxY
				&& player.maxZ + range > boss.minZ && player.minZ - range < boss.maxZ;
	}

	protected boolean visible() {
		return !titan.isRemoved() && (!(titan instanceof EntitySpiderTitan) || !titan.isInvisible());
	}

	protected boolean refresh() {
		float max = titan.getMaxHealth();
		max = Float.isFinite(max) && max > 0 ? max : 0;
		float hp = titan.getTitanHealth();
		hp = Float.isFinite(hp) ? Math.clamp(hp, 0, max) : 0;
		Component custom = titan.getCustomName();
		int form = variant(titan);
		boolean changed = name == null || variant != form || customName != custom;
		if (changed) {
			variant = form;
			customName = custom;
			name = custom != null ? custom : titan instanceof EntityWitherzilla wither
					? wither.getFormName(form == 1) : titan.getName();
			numericName = null;
		}
		if (changed || health != hp || maximum != max) {
			health = hp;
			maximum = max;
			revision++;
		}
		return changed;
	}

	private static int variant(EntityTitan titan) {
		return switch (titan) {
			case EntityCreeperTitan creeper -> creeper.getCharged() ? 1 : 0;
			case EntitySkeletonTitan skeleton -> skeleton.getSkeletonType();
			case EntityZombieTitan zombie -> (zombie.isVillager() ? 2 : 0) | (zombie.isBaby() ? 1 : 0);
			case EntityZombifiedPiglinTitan piglin -> piglin.isBaby() ? 1 : 0;
			// Keep the short Regnator flash without consuming the mob's combat RNG on the server.
			case EntityWitherzilla wither -> wither.getInvulTime() >= 1000
					|| wither.tickCount % 20 < 3 + (wither.tickCount / 20) % 3 ? 1 : 0;
			default -> 0;
		};
	}

	static BossBarColor automaticColor(EntityTitan titan) {
		return switch (titan) {
			case EntityWitherzilla ignored -> BossBarColor.PURPLE;
			case EntitySkeletonTitan skeleton -> skeleton.getSkeletonType() == 1 ? BossBarColor.PURPLE : BossBarColor.WHITE;
			case EntityMagmaCubeTitan ignored -> BossBarColor.RED;
			case EntitySpiderTitan ignored -> BossBarColor.RED;
			case EntityZombieTitan ignored -> BossBarColor.GREEN;
			case EntitySlimeTitan ignored -> BossBarColor.GREEN;
			case EntityCreeperTitan ignored -> BossBarColor.GREEN;
			case EntityZombifiedPiglinTitan ignored -> BossBarColor.YELLOW;
			case EntityBlazeTitan ignored -> BossBarColor.YELLOW;
			case EntityEnderColossus ignored -> BossBarColor.BLUE;
			case EntityIronGolemTitan ignored -> BossBarColor.BLUE;
			case EntityOmegafish ignored -> BossBarColor.PINK;
			default -> BossBarColor.WHITE;
		};
	}

	protected float progress() {
		return maximum > 0 ? health / maximum : 0;
	}

	protected Component title(boolean numbers) {
		if (!numbers) {
			return name;
		}
		// Avoid rebuilding a component for every point of damage on multi-million HP titans.
		long hp = roundedHealth(health);
		long max = roundedHealth(maximum);
		if (numericName == null || shownHealth != hp || shownMaximum != max) {
			shownHealth = hp;
			shownMaximum = max;
			numericName = Component.empty().append(name).append(" " + compact(hp) + "/" + compact(max));
		}
		return numericName;
	}

	static long roundedHealth(float value) {
		if (value < 1_000) {
			return Math.round(value);
		}
		int step = value < 999_950 ? 100 : 100_000;
		return value >= Long.MAX_VALUE ? Long.MAX_VALUE : Math.round((double) value / step) * step;
	}

	static String compact(long rounded) {
		if (rounded < 1_000) {
			return Long.toString(rounded);
		}
		int unit = rounded < 1_000_000 ? 1_000 : 1_000_000;
		long tenths = rounded / (unit / 10);
		String suffix = unit == 1_000 ? "K" : "M";
		return tenths % 10 == 0 ? tenths / 10 + suffix : tenths / 10 + "." + tenths % 10 + suffix;
	}
}

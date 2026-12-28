package net.byAqua3.thetitansneo.entity.titan;

import net.byAqua3.thetitansneo.loader.TheTitansNeoConfigs;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.GameRules;

public final class TitanWorldEffects {
	private TitanWorldEffects() {
	}

	private static boolean blocked() {
		return TheTitansNeoConfigs.getBoolean(TheTitansNeoConfigs.blockTitanTimeAndWeatherChanges, true);
	}

	static void advanceDayTime(ServerLevel level, long maxDayTime, long addTime) {
		if (blocked() || level.getDayTime() >= maxDayTime) {
			return;
		}
		level.setDayTime(level.getDayTime() + addTime);
		var packet = new ClientboundSetTimePacket(level.getGameTime(), level.getDayTime(), level.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT));
		for (ServerPlayer player : level.players()) {
			player.connection.send(packet);
		}
	}

	static void onEnderColossusRoar(ServerLevel level) {
		if (!blocked() && level.dimensionType().hasSkyLight() && level.isDay()) {
			level.setDayTime(level.getDayTime() + 14000L);
		}
	}

	static void setMidnight(ServerLevel level) {
		if (!blocked()) {
			level.setDayTime(18000L);
		}
	}

	static void clearWeather(ServerLevel level) {
		if (!blocked()) {
			level.setWeatherParameters(0, 0, false, false);
		}
	}

	static void applyWitherzillaWeather(ServerLevel level, LivingEntity target) {
		if (blocked()) {
			return;
		}
		boolean storm = !(target instanceof EntityEnderColossus);
		level.setWeatherParameters(0, storm ? 1000000 : 0, storm, storm);
	}

	public static void tryStartThunderstorm(ServerLevel level) {
		if (blocked()) {
			return;
		}
		for (Entity entity : level.getAllEntities()) {
			if (entity instanceof EntityEnderColossus && entity.isAlive()) {
				return;
			}
		}
		level.setWeatherParameters(0, ServerLevel.THUNDER_DURATION.sample(level.getRandom()), true, true);
	}
}

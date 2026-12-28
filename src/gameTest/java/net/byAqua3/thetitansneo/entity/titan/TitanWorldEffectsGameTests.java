package net.byAqua3.thetitansneo.entity.titan;

import net.byAqua3.thetitansneo.TheTitansNeo;
import net.byAqua3.thetitansneo.loader.TheTitansNeoConfigs;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.storage.ServerLevelData;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(TheTitansNeo.MODID)
@PrefixGameTestTemplate(false)
public class TitanWorldEffectsGameTests {
	@GameTest(templateNamespace = "minecraft", template = "bastion/mobs/empty")
	public static void titanTimeChangesAreOptIn(GameTestHelper helper) {
		var level = helper.getLevel();
		var option = TheTitansNeoConfigs.blockTitanTimeAndWeatherChanges;
		boolean original = option.get();
		long time = level.getDayTime();
		var titan = new EntityZombieTitan(level);
		titan.setWaiting(false);
		try {
			helper.assertTrue(option.getDefault(), "Titans must leave time and weather alone by default");
			option.set(true);
			level.setDayTime(6000L);
			level.updateSkyBrightness();
			titan.addDayTime(14000L, 50L);
			TitanWorldEffects.onEnderColossusRoar(level);
			TitanWorldEffects.setMidnight(level);
			helper.assertTrue(level.getDayTime() == 6000L, "A disabled Titan effect changed the time");

			option.set(false);
			titan.addDayTime(14000L, 50L);
			helper.assertTrue(level.getDayTime() == 6050L, "Awakening did not advance time");
			TitanWorldEffects.onEnderColossusRoar(level);
			helper.assertTrue(level.getDayTime() == 20050L, "Roaring did not advance daytime");
			TitanWorldEffects.setMidnight(level);
			helper.assertTrue(level.getDayTime() == 18000L, "Witherzilla did not set midnight");
		} finally {
			option.set(original);
			level.setDayTime(time);
			level.updateSkyBrightness();
		}
		helper.succeed();
	}

	@GameTest(templateNamespace = "minecraft", template = "bastion/mobs/empty")
	public static void titanWeatherChangesAreOptIn(GameTestHelper helper) {
		var level = helper.getLevel();
		var option = TheTitansNeoConfigs.blockTitanTimeAndWeatherChanges;
		boolean original = option.get();
		var data = (ServerLevelData) level.getLevelData();
		int clear = data.getClearWeatherTime();
		int rain = data.getRainTime();
		int thunder = data.getThunderTime();
		boolean raining = data.isRaining();
		boolean thundering = data.isThundering();
		var colossus = new EntityEnderColossus(level);
		try {
			option.set(true);
			level.setWeatherParameters(0, 1234, true, false);
			TitanWorldEffects.tryStartThunderstorm(level);
			TitanWorldEffects.clearWeather(level);
			TitanWorldEffects.applyWitherzillaWeather(level, null);
			TitanWorldEffects.applyWitherzillaWeather(level, colossus);
			helper.assertTrue(data.isRaining() && !data.isThundering() && data.getRainTime() == 1234 && data.getThunderTime() == 1234,
					"A disabled Titan effect changed the weather or its timers");

			option.set(false);
			TitanWorldEffects.tryStartThunderstorm(level);
			helper.assertTrue(data.isRaining() && data.isThundering(), "Expected a thunderstorm");
			TitanWorldEffects.clearWeather(level);
			helper.assertTrue(!data.isRaining() && !data.isThundering(), "Expected clear weather");
			TitanWorldEffects.applyWitherzillaWeather(level, null);
			helper.assertTrue(data.isThundering() && data.getThunderTime() == 1000000, "Expected Witherzilla's storm");
			TitanWorldEffects.applyWitherzillaWeather(level, colossus);
			helper.assertTrue(!data.isRaining() && !data.isThundering(), "Witherzilla should clear the sky against an Ender Colossus");
		} finally {
			option.set(original);
			level.setWeatherParameters(clear, rain, raining, thundering);
			data.setThunderTime(thunder);
		}
		helper.succeed();
	}
}

package net.byAqua3.thetitansneo.feature;

import net.byAqua3.thetitansneo.TheTitansNeo;
import net.byAqua3.thetitansneo.entity.titan.EntitySkeletonTitan;
import net.byAqua3.thetitansneo.entity.titan.EntitySpiderTitan;
import net.byAqua3.thetitansneo.loader.TheTitansNeoFeatures;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(TheTitansNeo.MODID)
@PrefixGameTestTemplate(false)
public class TitanSpawnGameTests {
	@GameTest(templateNamespace = "minecraft", template = "bastion/mobs/empty")
	public static void spiderJockeySpawnsAsOneGroup(GameTestHelper helper) {
		var level = helper.getLevel();
		var feature = TheTitansNeoFeatures.TITAN_SPAWN.get();
		var pos = helper.absolutePos(BlockPos.ZERO).atY(200);
		var spider = feature.createSpiderJockey(level);
		helper.assertTrue(spider != null, "Could not mount skeleton on spider");
		var mount = feature.generateTitan(level, level.random, spider, pos.getX(), pos.getY(), pos.getZ(), false, false);
		helper.assertTrue(mount instanceof EntitySpiderTitan, "Spider titan was not added");
		helper.assertTrue(mount.getFirstPassenger() instanceof EntitySkeletonTitan, "Skeleton rider is missing");
		helper.assertTrue(mount.getFirstPassenger().isAddedToLevel(), "Rider was not added to the level");
		CompoundTag saved = new CompoundTag();
		mount.save(saved);
		helper.assertTrue(saved.getList("Passengers", Tag.TAG_COMPOUND).size() == 1, "Missing saved rider");
		helper.assertTrue(feature.generateTitan(level, level.random, feature.createSpiderJockey(level),
				pos.getX(), pos.getY(), pos.getZ(), false, false) == null,
				"A second group bypassed spawn spacing");
		helper.succeed();
	}
}

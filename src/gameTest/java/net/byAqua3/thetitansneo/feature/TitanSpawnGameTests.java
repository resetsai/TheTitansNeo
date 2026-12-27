package net.byAqua3.thetitansneo.feature;

import net.byAqua3.thetitansneo.TheTitansNeo;
import net.byAqua3.thetitansneo.entity.titan.EntitySkeletonTitan;
import net.byAqua3.thetitansneo.entity.titan.EntitySpiderTitan;
import net.byAqua3.thetitansneo.loader.TheTitansNeoEntities;
import net.byAqua3.thetitansneo.loader.TheTitansNeoFeatures;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(TheTitansNeo.MODID)
@PrefixGameTestTemplate(false)
public class TitanSpawnGameTests {
	@GameTest(templateNamespace = "minecraft", template = "bastion/mobs/empty")
	public static void undeadTagsSurviveDataPackLoading(GameTestHelper helper) {
		for (String name : new String[] { "undead", "inverted_healing_and_harm", "sensitive_to_smite",
				"can_breathe_under_water", "wither_friends", "ignores_poison_and_regen" }) {
			var tag = TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.withDefaultNamespace(name));
			helper.assertTrue(EntityType.ZOMBIE.is(tag), "Missing vanilla zombie in " + name);
			helper.assertTrue(TheTitansNeoEntities.ZOMBIFIED_PIGLIN_TITAN.get().is(tag), "Missing titan in " + name);
			helper.assertTrue(TheTitansNeoEntities.ZOMBIFIED_PIGLIN_TITAN_MINION.get().is(tag), "Missing minion in " + name);
		}
		helper.succeed();
	}

	@GameTest(templateNamespace = "minecraft", template = "bastion/mobs/empty")
	public static void biomeSpawnsMatchEntityCategories(GameTestHelper helper) {
		var biomes = helper.getLevel().registryAccess().registryOrThrow(Registries.BIOME);
		for (String name : new String[] { "the_void", "the_nowhere" }) {
			var biome = biomes.get(ResourceLocation.fromNamespaceAndPath(TheTitansNeo.MODID, name));
			helper.assertTrue(biome != null, "Missing biome " + name);
			var settings = biome.getMobSettings();
			helper.assertTrue(!settings.getMobs(MobCategory.MONSTER).isEmpty(), "Missing monsters in " + name);
			for (var category : MobCategory.values()) {
				for (var entry : settings.getMobs(category).unwrap()) {
					helper.assertTrue(entry.type.getCategory() == category, "Wrong category for " + entry.type + " in " + name);
				}
			}
		}
		helper.succeed();
	}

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

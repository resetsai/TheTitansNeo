package net.byAqua3.thetitansneo.feature;

import java.util.Optional;

import net.byAqua3.thetitansneo.TheTitansNeo;
import net.byAqua3.thetitansneo.entity.titan.EntitySkeletonTitan;
import net.byAqua3.thetitansneo.entity.titan.EntitySpiderTitan;
import net.byAqua3.thetitansneo.entity.titan.EntityTitan;
import net.byAqua3.thetitansneo.loader.TheTitansNeoEntities;
import net.byAqua3.thetitansneo.loader.TheTitansNeoFeatures;
import net.byAqua3.thetitansneo.trigger.TriggerTitanDeath;
import net.byAqua3.thetitansneo.trigger.TriggerTitanWake;
import net.minecraft.advancements.critereon.EntityPredicate;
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
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(TheTitansNeo.MODID)
@PrefixGameTestTemplate(false)
public class TitanSpawnGameTests {
	@GameTest(templateNamespace = "minecraft", template = "bastion/mobs/empty")
	public static void spiderJockeyCriteriaCheckBothEntities(GameTestHelper helper) {
		var level = helper.getLevel();
		var player = FakePlayerFactory.getMinecraft(level);
		var id = ResourceLocation.fromNamespaceAndPath(TheTitansNeo.MODID, "entity/kill_spider_jockey_titan");
		var criteria = level.getServer().getAdvancements().get(id).value().criteria();
		var spiderRule = (TriggerTitanDeath.Instance) criteria.get("thetitansneo:kill_spider_jockey_titan_from_spider_titan").triggerInstance();
		var riderRule = (TriggerTitanDeath.Instance) criteria.get("thetitansneo:kill_spider_jockey_titan_from_skeleton_titan").triggerInstance();
		var spider = TheTitansNeoFeatures.TITAN_SPAWN.get().createSpiderJockey(level);
		var skeleton = spider.getFirstPassenger();
		helper.assertTrue(spiderRule.matches(player, EntityPredicate.createContext(player, spider)), "Expected a spider with a skeleton");
		helper.assertTrue(riderRule.matches(player, EntityPredicate.createContext(player, skeleton)), "Expected a skeleton on a spider");

		skeleton.stopRiding();
		var pig = EntityType.PIG.create(level);
		helper.assertTrue(pig.startRiding(spider, true), "Cannot set up non-skeleton passenger");
		helper.assertTrue(skeleton.startRiding(pig, true), "Cannot set up non-spider vehicle");
		helper.assertTrue(!spiderRule.matches(player, EntityPredicate.createContext(player, spider)), "Wrong passenger accepted");
		helper.assertTrue(!riderRule.matches(player, EntityPredicate.createContext(player, skeleton)), "Wrong mount accepted");
		helper.succeed();
	}

	@GameTest(templateNamespace = "minecraft", template = "bastion/mobs/empty")
	public static void optionalEntityConditionsMatchWhenOmitted(GameTestHelper helper) {
		var player = FakePlayerFactory.getMinecraft(helper.getLevel());
		var context = EntityPredicate.createContext(player, player);
		var wake = new TriggerTitanWake.Instance(Optional.empty(), Optional.empty());
		var death = new TriggerTitanDeath.Instance(Optional.empty(), Optional.empty());
		helper.assertTrue(wake.matches(player, context), "Unfiltered wake should match");
		helper.assertTrue(death.matches(player, context), "Unfiltered death should match");
		helper.succeed();
	}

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
		// Probe the wide mount and the taller rider separately, away from the spawn anchor.
		var besideMount = pos.offset(10, 2, 0);
		var aboveMount = pos.above(18);
		var originalSide = level.getBlockState(besideMount);
		var originalTop = level.getBlockState(aboveMount);
		EntityTitan mount;
		try {
			level.setBlockAndUpdate(besideMount, Blocks.STONE.defaultBlockState());
			level.setBlockAndUpdate(aboveMount, Blocks.GLASS.defaultBlockState());
			mount = feature.generateTitan(level, level.random, spider, pos.getX(), pos.getY(), pos.getZ(), false, false);
			helper.assertTrue(level.getBlockState(besideMount).is(Blocks.STONE), "Spider spawn removed terrain");
			helper.assertTrue(level.getBlockState(aboveMount).is(Blocks.GLASS), "Rider spawn removed terrain");
		} finally {
			level.setBlockAndUpdate(besideMount, originalSide);
			level.setBlockAndUpdate(aboveMount, originalTop);
		}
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

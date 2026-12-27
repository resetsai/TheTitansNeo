package net.byAqua3.thetitansneo.bossbar;

import static net.byAqua3.thetitansneo.loader.TheTitansNeoEntities.*;
import static net.minecraft.world.BossEvent.BossBarColor.*;

import java.util.UUID;

import com.mojang.authlib.GameProfile;

import net.byAqua3.thetitansneo.TheTitansNeo;
import net.byAqua3.thetitansneo.entity.titan.EntityTitan;
import net.byAqua3.thetitansneo.network.TitanBarSettings;
import net.byAqua3.thetitansneo.network.TitanBarSettings.Color;
import net.byAqua3.thetitansneo.network.TitanBarSettings.Overlay;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundBossEventPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.BossEvent.BossBarColor;
import net.minecraft.world.BossEvent.BossBarOverlay;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(TheTitansNeo.MODID)
@PrefixGameTestTemplate(false)
public class TitanBossBarGameTests {
	private static final TitanBarSettings VANILLA = new TitanBarSettings(true, 256, Color.AUTO, Overlay.PROGRESS, false);

	private static final class Capture extends ServerGamePacketListenerImpl implements ClientboundBossEventPacket.Handler {
		private UUID id;
		private Component title;
		private float progress;
		private BossBarColor color;
		private BossBarOverlay style;
		private int packets;

		Capture(ServerLevel level) {
			this(new FakePlayer(level, new GameProfile(UUID.randomUUID(), "BarTester")));
		}

		private Capture(ServerPlayer player) {
			super(player.getServer(), new Connection(PacketFlow.SERVERBOUND), player,
					CommonListenerCookie.createInitial(player.getGameProfile(), false));
			player.connection = this;
			player.setPos(0, 100, 0);
		}

		@Override
		public void send(Packet<?> packet) {
			if (packet instanceof ClientboundBossEventPacket boss) {
				packets++;
				boss.dispatch(this);
			}
		}

		@Override
		public void add(UUID id, Component title, float progress, BossBarColor color, BossBarOverlay style,
				boolean dark, boolean music, boolean fog) {
			if (this.id != null || dark || music || fog) {
				throw new AssertionError("Duplicate bar or unwanted world effect");
			}
			this.id = id;
			updateProgress(id, progress);
			updateName(id, title);
			updateStyle(id, color, style);
		}

		private void check(UUID id) {
			if (!id.equals(this.id)) {
				throw new AssertionError("Updated an unknown or removed bar");
			}
		}

		@Override
		public void updateProgress(UUID id, float progress) {
			check(id);
			if (!(progress >= 0 && progress <= 1)) {
				throw new AssertionError("Invalid boss progress " + progress);
			}
			this.progress = progress;
		}

		@Override
		public void updateName(UUID id, Component title) {
			check(id);
			this.title = title;
		}

		@Override
		public void updateStyle(UUID id, BossBarColor color, BossBarOverlay style) {
			check(id);
			this.color = color;
			this.style = style;
		}

		@Override
		public void remove(UUID id) {
			check(id);
			this.id = null;
		}
	}

	@GameTest(templateNamespace = "minecraft", template = "bastion/mobs/empty")
	public static void viewersShareOnlyMatchingEvents(GameTestHelper helper) {
		var level = helper.getLevel();
		var boss = SKELETON_TITAN.get().create(level);
		boss.setPos(0, 100, 0);
		var first = new Capture(level);
		var second = new Capture(level);
		var hidden = new Capture(level);
		var bars = ServerTitanBossBars.INSTANCE;
		try {
			boss.startSeenByPlayer(first.player);
			boss.startSeenByPlayer(hidden.player);
			bars.configure(first.player, VANILLA);
			bars.configure(second.player, new TitanBarSettings(true, 32, Color.AUTO, Overlay.PROGRESS, false));
			boss.startSeenByPlayer(second.player);
			boss.startSeenByPlayer(second.player);
			for (int i = 0; i < 10_000; i++) {
				bars.update();
			}
			helper.assertTrue(first.id != null && first.id.equals(second.id), "Same style should share an event");
			helper.assertTrue(first.packets == 1 && second.packets == 1 && hidden.packets == 0, "Unexpected idle packets");
			UUID original = first.id;
			bars.configure(second.player, new TitanBarSettings(true, 32, Color.BLUE, Overlay.NOTCHED_6, true));
			bars.update();
			helper.assertTrue(!original.equals(second.id) && second.color == BLUE && second.style == BossBarOverlay.NOTCHED_6,
					"Style was not isolated");
			helper.assertTrue(first.packets == 1 && first.color == WHITE, "Changed another player's bar");
			boss.setTitanHealth(boss.getMaxHealth() / 2);
			bars.update();
			helper.assertTrue(first.packets == 2 && first.progress == 0.5F && second.progress == 0.5F, "Damage not synchronized");
			helper.assertTrue(!first.title.getString().contains("/") && second.title.getString().contains("/"), "Numeric setting leaked");
			boss.setSkeletonType(1);
			bars.update();
			helper.assertTrue(first.id.equals(original) && first.color == PURPLE && second.color == BLUE
					&& first.title.equals(boss.getName()), "Wither skeleton form not refreshed");
			boss.setCustomName(Component.literal("Test"));
			boss.setTitanHealth(boss.getMaxHealth());
			bars.update();
			helper.assertTrue(first.title.getString().equals("Test") && first.progress == 1, "Rename or healing failed");
			for (float hp : new float[] { Float.NaN, Float.POSITIVE_INFINITY, -10, 0 }) {
				boss.setTitanHealth(hp);
				bars.update();
				helper.assertTrue(first.progress == 0 && first.id.equals(original), "Invalid health or death removed the bar early");
			}
			bars.configure(first.player, TitanBarSettings.DISABLED);
			helper.assertTrue(first.id == null && second.id != null, "Mode switch leaked");
			bars.disconnect(second.player);
			bars.update();
			helper.assertTrue(second.id == null && hidden.packets == 0, "Logout or disabled mode leaked");
		} finally {
			for (var client : new Capture[] { first, second, hidden }) {
				boss.stopSeenByPlayer(client.player);
				bars.disconnect(client.player);
			}
		}
		helper.succeed();
	}

	@GameTest(templateNamespace = "minecraft", template = "bastion/mobs/empty")
	public static void visibilityFollowsSpiderAndTracking(GameTestHelper helper) {
		var level = helper.getLevel();
		var bars = new ServerTitanBossBars();
		var client = new Capture(level);
		var spider = CAVE_SPIDER_TITAN.get().create(level);
		spider.setPos(100, 100, 0);
		bars.configure(client.player, VANILLA);
		bars.track(client.player, spider);
		bars.update();
		var original = client.id;
		helper.assertTrue(original != null, "Spider missing");
		spider.setBonusID(4);
		bars.update();
		helper.assertTrue(client.id == null, "Invisible spider was shown");
		spider.setBonusID(0);
		bars.update();
		helper.assertTrue(original.equals(client.id), "Spider did not return");
		bars.configure(client.player, new TitanBarSettings(true, 16, Color.AUTO, Overlay.PROGRESS, false));
		bars.update();
		helper.assertTrue(client.id == null, "Range edit ignored");
		client.player.setPos(98, 100, 0);
		bars.update();
		helper.assertTrue(original.equals(client.id), "Reentry failed");
		client.player.setPos(300, 100, 0);
		bars.update();
		helper.assertTrue(client.id == null, "Range exit failed");
		client.player.setPos(98, 100, 0);
		bars.update();
		bars.untrack(client.player, spider);
		bars.update();
		helper.assertTrue(client.id == null && client.packets == 8, "Unexpected tracking transitions");
		helper.succeed();
	}

	@GameTest(templateNamespace = "minecraft", template = "bastion/mobs/empty")
	public static void hugeHealthUpdatesKeepTheSameRoundedTitle(GameTestHelper helper) {
		var boss = WITHERZILLA.get().create(helper.getLevel());
		var bar = new TitanBarState(boss);
		boss.tickCount = 0;
		bar.refresh();
		helper.assertTrue(bar.title(false).getString().equals("Regnator"), "Missing alias");
		boss.tickCount = 10;
		bar.refresh();
		var full = bar.title(true);
		helper.assertTrue(full.getString().endsWith(" 20M/20M") && !bar.title(false).getString().equals("Regnator"), "Bad full title");
		boss.setTitanHealth(19_999_994);
		bar.refresh();
		helper.assertTrue(bar.title(true) == full && bar.progress() < 1, "Tiny change rebuilt the title or lost progress");
		boss.setTitanHealth(10_000_000);
		bar.refresh();
		helper.assertTrue(bar.title(true).getString().endsWith(" 10M/20M") && bar.progress() == 0.5F, "Bad half-health title");
		boss.setInvulTime(1000);
		bar.refresh();
		helper.assertTrue(bar.title(false).getString().equals("Regnator"), "Missing invulnerable alias");
		boss.setCustomName(Component.literal("Name tag"));
		bar.refresh();
		helper.assertTrue(bar.title(true).getString().equals("Name tag 10M/20M"), "Custom name lost");
		helper.succeed();
	}

	@GameTest(templateNamespace = "minecraft", template = "bastion/mobs/empty")
	public static void barNamesFollowTheEntityVariant(GameTestHelper helper) {
		var zombie = ZOMBIE_TITAN.get().create(helper.getLevel());
		var zombieBar = new TitanBarState(zombie);
		zombieBar.refresh();
		zombie.setBaby(true);
		zombieBar.refresh();
		helper.assertTrue(zombieBar.title(false).equals(zombie.getName()), "Baby zombie title not updated");
		zombie.setVillager(true);
		zombieBar.refresh();
		helper.assertTrue(zombieBar.title(false).equals(zombie.getName()), "Villager title not updated");

		var piglin = ZOMBIFIED_PIGLIN_TITAN.get().create(helper.getLevel());
		var piglinBar = new TitanBarState(piglin);
		piglinBar.refresh();
		piglin.setBaby(true);
		piglinBar.refresh();
		helper.assertTrue(piglinBar.title(false).equals(piglin.getName()), "Baby piglin title not updated");

		var creeper = CREEPER_TITAN.get().create(helper.getLevel());
		var creeperBar = new TitanBarState(creeper);
		creeperBar.refresh();
		creeper.setCharged(true);
		creeperBar.refresh();
		helper.assertTrue(creeperBar.title(false).equals(creeper.getName()), "Charged creeper title not updated");
		helper.succeed();
	}

	@GameTest(templateNamespace = "minecraft", template = "bastion/mobs/empty")
	public static void allTitanTypesUseNativeBars(GameTestHelper helper) {
		checkType(helper, SNOW_GOLEM_TITAN.get(), WHITE);
		checkType(helper, SLIME_TITAN.get(), GREEN);
		checkType(helper, MAGMACUBE_TITAN.get(), RED);
		checkType(helper, OMEGAFISH.get(), PINK);
		checkType(helper, ZOMBIE_TITAN.get(), GREEN);
		checkType(helper, SKELETON_TITAN.get(), WHITE);
		checkType(helper, CREEPER_TITAN.get(), GREEN);
		checkType(helper, SPIDER_TITAN.get(), RED);
		checkType(helper, CAVE_SPIDER_TITAN.get(), RED);
		checkType(helper, ZOMBIFIED_PIGLIN_TITAN.get(), YELLOW);
		checkType(helper, BLAZE_TITAN.get(), YELLOW);
		checkType(helper, ENDER_COLOSSUS.get(), BLUE);
		checkType(helper, GHAST_TITAN.get(), WHITE);
		checkType(helper, IRON_GOLEM_TITAN.get(), BLUE);
		checkType(helper, WITHERZILLA.get(), PURPLE);
		helper.succeed();
	}

	private static void checkType(GameTestHelper helper, EntityType<? extends EntityTitan> type, BossBarColor color) {
		var level = helper.getLevel();
		var boss = type.create(level);
		boss.setPos(0, 100, 0);
		var client = new Capture(level);
		var bars = new ServerTitanBossBars();
		bars.configure(client.player, VANILLA);
		bars.track(client.player, boss);
		bars.update();
		helper.assertTrue(client.id != null && client.style == BossBarOverlay.PROGRESS && client.color == color,
				"Unexpected bar for " + type);
		bars.untrack(client.player, boss);
		helper.assertTrue(client.id == null, "Leaked bar for " + type);
	}
}

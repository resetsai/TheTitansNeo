package net.byAqua3.thetitansneo.bossbar;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import net.byAqua3.thetitansneo.entity.titan.EntityTitan;
import net.byAqua3.thetitansneo.network.TitanBarSettings;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Server thread only. Tracking is independent of the player's current HUD preference. */
public final class ServerTitanBossBars {
	public static final ServerTitanBossBars INSTANCE = new ServerTitanBossBars();

	private final Map<ServerPlayer, Viewer> viewers = new IdentityHashMap<>();
	private final Map<EntityTitan, Bar> active = new IdentityHashMap<>();

	private static final class Viewer {
		final ServerPlayer player;
		final List<EntityTitan> tracked = new ArrayList<>();
		TitanBarSettings settings = TitanBarSettings.DISABLED;

		Viewer(ServerPlayer player) {
			this.player = player;
		}
	}

	public void track(ServerPlayer player, EntityTitan titan) {
		Viewer viewer = viewers.computeIfAbsent(player, Viewer::new);
		if (!viewer.tracked.contains(titan)) {
			viewer.tracked.add(titan);
			if (viewer.settings.enabled()) {
				active.computeIfAbsent(titan, Bar::new).subscribe(viewer);
			}
		}
	}

	public void untrack(ServerPlayer player, EntityTitan titan) {
		Viewer viewer = viewers.get(player);
		if (viewer != null && viewer.tracked.remove(titan) && viewer.settings.enabled()) {
			unsubscribe(viewer, titan);
		}
	}

	public void configure(ServerPlayer player, TitanBarSettings settings) {
		Viewer viewer = viewers.computeIfAbsent(player, Viewer::new);
		TitanBarSettings old = viewer.settings;
		if (old.equals(settings)) {
			return;
		}
		viewer.settings = settings;
		if (old.enabled() == settings.enabled() && old.sameStyle(settings)) {
			return; // A range-only edit keeps the native bar ID and interpolation.
		}
		for (EntityTitan titan : viewer.tracked) {
			if (old.enabled()) {
				unsubscribe(viewer, titan);
			}
			if (settings.enabled()) {
				active.computeIfAbsent(titan, Bar::new).subscribe(viewer);
			}
		}
	}

	private void unsubscribe(Viewer viewer, EntityTitan titan) {
		Bar bar = active.get(titan);
		if (bar != null && bar.unsubscribe(viewer)) {
			active.remove(titan);
		}
	}

	void disconnect(ServerPlayer player) {
		Viewer viewer = viewers.remove(player);
		if (viewer != null && viewer.settings.enabled()) {
			for (EntityTitan titan : viewer.tracked) {
				unsubscribe(viewer, titan);
			}
		}
	}

	@SubscribeEvent
	public void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
		if (event.getEntity() instanceof ServerPlayer player) {
			disconnect(player);
		}
	}

	@SubscribeEvent
	public void onClone(PlayerEvent.Clone event) {
		if (event.getOriginal() instanceof ServerPlayer player) {
			disconnect(player);
		}
	}

	@SubscribeEvent
	public void onStop(ServerStoppedEvent event) {
		viewers.clear();
		active.clear();
	}

	@SubscribeEvent
	public void onTick(ServerTickEvent.Post event) {
		update();
	}

	void update() {
		if (!active.isEmpty()) {
			active.forEach((titan, bar) -> bar.update());
		}
	}

	private static final class Subscription {
		final Viewer viewer;
		boolean shown;

		Subscription(Viewer viewer) {
			this.viewer = viewer;
		}
	}

	// Players share the same vanilla event even when their display ranges differ.
	private static final class Group {
		final TitanBarSettings style;
		final List<Subscription> subscriptions = new ArrayList<>();
		ServerBossEvent event;
		int revision;

		Group(TitanBarSettings style) {
			this.style = style;
		}

		void refresh(Bar bar) {
			if (event != null && revision == bar.revision) {
				return;
			}
			revision = bar.revision;
			var color = style.color().resolve(TitanBarState.automaticColor(bar.titan));
			var title = bar.title(style.showHealth());
			if (event == null) {
				event = new ServerBossEvent(title, color, style.overlay().style);
			} else {
				if (event.getName() != title) {
					event.setName(title);
				}
				event.setColor(color);
			}
			event.setProgress(bar.progress());
		}
	}

	private static final class Bar extends TitanBarState {
		final List<Group> groups = new ArrayList<>();

		Bar(EntityTitan titan) {
			super(titan);
		}

		void subscribe(Viewer viewer) {
			for (Group group : groups) {
				if (group.style.sameStyle(viewer.settings)) {
					group.subscriptions.add(new Subscription(viewer));
					return;
				}
			}
			Group group = new Group(viewer.settings);
			group.subscriptions.add(new Subscription(viewer));
			groups.add(group);
		}

		boolean unsubscribe(Viewer viewer) {
			for (int i = 0; i < groups.size(); i++) {
				Group group = groups.get(i);
				for (int j = 0; j < group.subscriptions.size(); j++) {
					Subscription subscription = group.subscriptions.get(j);
					if (subscription.viewer == viewer) {
						if (subscription.shown) {
							group.event.removePlayer(viewer.player);
						}
						group.subscriptions.remove(j);
						if (group.subscriptions.isEmpty()) {
							groups.remove(i);
						}
						return groups.isEmpty();
					}
				}
			}
			return groups.isEmpty();
		}

		void update() {
			boolean visible = visible();
			boolean refreshed = false;
			for (int i = 0; i < groups.size(); i++) {
				Group group = groups.get(i);
				boolean ready = false;
				for (int j = 0; j < group.subscriptions.size(); j++) {
					Subscription subscription = group.subscriptions.get(j);
					Viewer viewer = subscription.viewer;
					ServerPlayer player = viewer.player;
					if (!visible || player.isRemoved() || player.level() != titan.level()
							|| !inRange(player.getBoundingBox(), titan.getBoundingBox(), viewer.settings.range())) {
						if (subscription.shown) {
							subscription.shown = false;
							group.event.removePlayer(player);
						}
						continue;
					}
					if (!refreshed) {
						refresh();
						refreshed = true;
					}
					if (!ready) {
						group.refresh(this);
						ready = true;
					}
					if (!subscription.shown) {
						group.event.addPlayer(player);
						subscription.shown = true;
					}
				}
			}
		}
	}
}

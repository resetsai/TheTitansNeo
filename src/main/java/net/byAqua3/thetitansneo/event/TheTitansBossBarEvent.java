package net.byAqua3.thetitansneo.event;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.systems.RenderSystem;

import net.byAqua3.thetitansneo.entity.IBossBarDisplay;
import net.byAqua3.thetitansneo.entity.titan.EntityTitan;
import net.byAqua3.thetitansneo.loader.TheTitansNeoConfigs;
import net.byAqua3.thetitansneo.network.TitanBarSettings;
import net.byAqua3.thetitansneo.network.TitanBarSettings.Mode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.Connection;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.CustomizeGuiOverlayEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.network.PacketDistributor;

public final class TheTitansBossBarEvent {
	public static final TheTitansBossBarEvent INSTANCE = new TheTitansBossBarEvent();

	private final List<CustomTitanBar> tracked = new ArrayList<>();
	private LocalPlayer player;
	private TitanBarSettings sent = TitanBarSettings.DISABLED;
	private int pendingRemovals;
	private boolean custom;
	private int nextY;

	private TheTitansBossBarEvent() {}

	@SubscribeEvent(priority = EventPriority.LOWEST)
	public void onJoin(EntityJoinLevelEvent event) {
		if (event.getEntity() instanceof EntityTitan titan && titan instanceof IBossBarDisplay display && event.getLevel().isClientSide()) {
			tracked.add(new CustomTitanBar(titan, display));
		}
	}

	@SubscribeEvent
	public void onLeave(EntityLeaveLevelEvent event) {
		if (event.getEntity() instanceof EntityTitan titan && event.getLevel().isClientSide()) {
			tracked.removeIf(bar -> bar.belongsTo(titan));
		}
	}

	@SubscribeEvent
	public void onUnload(LevelEvent.Unload event) {
		if (event.getLevel().isClientSide()) {
			tracked.clear();
			custom = false;
		}
	}

	@SubscribeEvent
	public void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
		tracked.clear();
		custom = false;
		player = null;
		sent = TitanBarSettings.DISABLED;
		pendingRemovals = 0;
	}

	public void onBarsRemoved(Connection connection) {
		if (player != null && player.connection.getConnection() == connection && pendingRemovals > 0) {
			pendingRemovals--;
		}
	}

	@SubscribeEvent
	public void onTick(ClientTickEvent.Post event) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null) {
			return;
		}
		boolean newPlayer = player != mc.player;
		player = mc.player;
		Mode mode = TheTitansNeoConfigs.titanBossBarMode.get();
		if (mode == Mode.VANILLA) {
			int range = TheTitansNeoConfigs.titanBossBarRange.get();
			var color = TheTitansNeoConfigs.vanillaBossBarColor.get();
			var overlay = TheTitansNeoConfigs.vanillaBossBarOverlay.get();
			boolean numbers = TheTitansNeoConfigs.vanillaBossBarShowHealth.get();
			if (newPlayer || !sent.enabled() || range != sent.range() || color != sent.color()
					|| overlay != sent.overlay() || numbers != sent.showHealth()) {
				sent = new TitanBarSettings(true, range, color, overlay, numbers);
				PacketDistributor.sendToServer(sent);
			}
		} else if (sent.enabled()) {
			sent = TitanBarSettings.DISABLED;
			pendingRemovals++;
			PacketDistributor.sendToServer(sent);
		}
		if (mode != Mode.CUSTOM || pendingRemovals != 0) {
			if (custom) {
				tracked.forEach(CustomTitanBar::hide);
				custom = false;
			}
			return;
		}
		custom = true;
		if (tracked.isEmpty() || mc.isPaused()) {
			return;
		}
		int range = TheTitansNeoConfigs.titanBossBarRange.get();
		boolean animated = TheTitansNeoConfigs.titanBossBarAnimated.get();
		for (int i = 0; i < tracked.size(); i++) {
			tracked.get(i).update(player.getBoundingBox(), range, animated);
		}
	}

	// Draw below the native stack. Never translate its pose stack or cancel another mod's event.
	@SubscribeEvent
	public void onPre(RenderGuiLayerEvent.Pre event) {
		if (custom && VanillaGuiLayers.BOSS_OVERLAY.equals(event.getName())) {
			nextY = 12;
		}
	}

	@SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
	public void onProgress(CustomizeGuiOverlayEvent.BossEventProgress event) {
		if (custom) {
			nextY = event.getY() + event.getIncrement();
		}
	}

	@SubscribeEvent
	public void onPost(RenderGuiLayerEvent.Post event) {
		if (!custom || tracked.isEmpty() || !VanillaGuiLayers.BOSS_OVERLAY.equals(event.getName())) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc.options.hideGui || mc.player == null) {
			return;
		}
		var graphics = event.getGuiGraphics();
		int limit = graphics.guiHeight() / 3;
		int y = nextY;
		RenderSystem.enableBlend();
		try {
			for (int i = 0; i < tracked.size() && y < limit; i++) {
				y = tracked.get(i).draw(graphics, mc.font, y);
			}
		} finally {
			RenderSystem.disableBlend();
		}
	}
}

package com.starafktimer;

import com.google.inject.Provides;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.GameObject;
import net.runelite.api.NPC;
import net.runelite.api.Player;
import net.runelite.api.Scene;
import net.runelite.api.Tile;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.GameObjectDespawned;
import net.runelite.api.events.GameObjectSpawned;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.NpcDespawned;
import net.runelite.api.events.NpcSpawned;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.overlay.OverlayManager;

@PluginDescriptor(
		name = "Star AFK Timer",
		description = "Dims the screen while mining Shooting Stars and shows a simple current-layer timer",
		tags = {"shooting", "stars", "mining", "afk", "overlay", "timer"}
)
public class StarAfkTimerPlugin extends Plugin
{
	private static final int STAR_HEALTH_NPC = 10629;

	private static final int STAR_T1_OBJECT = 41229;
	private static final int STAR_T2_OBJECT = 41228;
	private static final int STAR_T3_OBJECT = 41227;
	private static final int STAR_T4_OBJECT = 41226;
	private static final int STAR_T5_OBJECT = 41225;
	private static final int STAR_T6_OBJECT = 41224;
	private static final int STAR_T7_OBJECT = 41223;
	private static final int STAR_T8_OBJECT = 41021;
	private static final int STAR_T9_OBJECT = 41020;

	private static final int LAYER_DURATION_TICKS = 700;

	@Inject
	private Client client;

	@Inject
	private OverlayManager overlayManager;

	@Inject
	private StarAfkTimerOverlay overlay;

	@Inject
	private StarAfkTimerConfig config;

	private GameObject starObject;
	private NPC starNpc;
	private WorldPoint starLocation;
	private int starTier = -1;

	private boolean currentlyMiningStar = false;
	private int estimatedLayerTicks = -1;

	@Provides
	StarAfkTimerConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(StarAfkTimerConfig.class);
	}

	@Override
	protected void startUp()
	{
		overlayManager.add(overlay);
		resetStar();
	}

	@Override
	protected void shutDown()
	{
		overlayManager.remove(overlay);
		resetStar();
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged event)
	{
		switch (event.getGameState())
		{
			case HOPPING:
			case LOGGING_IN:
			case LOGIN_SCREEN:
				resetStar();
				break;
			default:
				break;
		}
	}

	@Subscribe
	public void onGameObjectSpawned(GameObjectSpawned event)
	{
		GameObject object = event.getGameObject();
		int tier = getTier(object.getId());

		if (tier < 0)
		{
			return;
		}

		setStar(object, tier);
	}

	@Subscribe
	public void onGameObjectDespawned(GameObjectDespawned event)
	{
		GameObject object = event.getGameObject();

		if (starObject == null)
		{
			return;
		}

		if (object.equals(starObject) || sameTile(object.getWorldLocation(), starLocation))
		{
			resetStar();
		}
	}

	@Subscribe
	public void onNpcSpawned(NpcSpawned event)
	{
		NPC npc = event.getNpc();

		if (npc.getId() != STAR_HEALTH_NPC)
		{
			return;
		}

		if (isNpcForCurrentStar(npc))
		{
			starNpc = npc;
			updateLayerTimerFromHealth();
		}
	}

	@Subscribe
	public void onNpcDespawned(NpcDespawned event)
	{
		if (event.getNpc().equals(starNpc))
		{
			starNpc = null;
			estimatedLayerTicks = -1;
		}
	}

	@Subscribe
	public void onGameTick(GameTick event)
	{
		Player player = client.getLocalPlayer();

		if (player == null)
		{
			currentlyMiningStar = false;
			return;
		}

		if (starObject == null || starLocation == null)
		{
			scanSceneForStar();
		}

		if (starNpc == null)
		{
			scanForStarNpc();
		}

		if (starLocation == null && starObject == null)
		{
			currentlyMiningStar = false;
			return;
		}

		currentlyMiningStar = isLikelyMining(player) && isNearStar(player.getWorldLocation());

		updateLayerTimerFromHealth();
	}

	boolean shouldRenderOverlay()
	{
		if (!config.enabled())
		{
			return false;
		}

		if (starLocation == null && starObject == null)
		{
			return false;
		}

		return currentlyMiningStar;
	}

	int getStarTier()
	{
		return starTier;
	}

	int getEstimatedLayerTicks()
	{
		return estimatedLayerTicks;
	}

	private void setStar(GameObject object, int tier)
	{
		WorldPoint location = object.getWorldLocation();

		boolean changed = starLocation == null
				|| !sameTile(starLocation, location)
				|| starTier != tier;

		starObject = object;
		starLocation = location;
		starTier = tier;

		if (changed)
		{
			estimatedLayerTicks = -1;
		}

		if (starNpc != null && !isNpcForCurrentStar(starNpc))
		{
			starNpc = null;
		}
	}

	private void scanSceneForStar()
	{
		Scene scene = client.getScene();

		if (scene == null)
		{
			return;
		}

		Tile[][][] tiles = scene.getTiles();
		int plane = client.getPlane();

		if (plane < 0 || plane >= tiles.length)
		{
			return;
		}

		Player player = client.getLocalPlayer();
		WorldPoint playerLocation = player == null ? null : player.getWorldLocation();

		GameObject bestObject = null;
		int bestTier = -1;
		int bestDistance = Integer.MAX_VALUE;

		for (Tile[] row : tiles[plane])
		{
			for (Tile tile : row)
			{
				if (tile == null)
				{
					continue;
				}

				GameObject[] gameObjects = tile.getGameObjects();

				if (gameObjects == null)
				{
					continue;
				}

				for (GameObject object : gameObjects)
				{
					if (object == null)
					{
						continue;
					}

					int tier = getTier(object.getId());

					if (tier < 0)
					{
						continue;
					}

					int distance = playerLocation == null
							? 0
							: playerLocation.distanceTo(object.getWorldLocation());

					if (distance < bestDistance)
					{
						bestObject = object;
						bestTier = tier;
						bestDistance = distance;
					}
				}
			}
		}

		if (bestObject != null)
		{
			setStar(bestObject, bestTier);
		}
	}

	private void scanForStarNpc()
	{
		for (NPC npc : client.getNpcs())
		{
			if (npc.getId() == STAR_HEALTH_NPC && isNpcForCurrentStar(npc))
			{
				starNpc = npc;
				updateLayerTimerFromHealth();
				return;
			}
		}
	}

	private boolean isNpcForCurrentStar(NPC npc)
	{
		if (npc == null)
		{
			return false;
		}

		if (starLocation == null)
		{
			return true;
		}

		return npc.getWorldLocation().distanceTo(starLocation) <= 3;
	}

	private void updateLayerTimerFromHealth()
	{
		if (starNpc == null)
		{
			return;
		}

		int ratio = starNpc.getHealthRatio();
		int scale = starNpc.getHealthScale();

		if (ratio < 0 || scale <= 0)
		{
			return;
		}

		estimatedLayerTicks = Math.max(0, Math.min(
				LAYER_DURATION_TICKS,
				(int) Math.ceil(LAYER_DURATION_TICKS * ((double) ratio / scale))
		));
	}

	private boolean isLikelyMining(Player player)
	{
		return player.getAnimation() != -1;
	}

	private boolean isNearStar(WorldPoint playerLocation)
	{
		if (playerLocation == null || starLocation == null)
		{
			return false;
		}

		return playerLocation.distanceTo(starLocation) <= 2;
	}

	private boolean sameTile(WorldPoint a, WorldPoint b)
	{
		if (a == null || b == null)
		{
			return false;
		}

		return a.getX() == b.getX()
				&& a.getY() == b.getY()
				&& a.getPlane() == b.getPlane();
	}

	private int getTier(int objectId)
	{
		switch (objectId)
		{
			case STAR_T1_OBJECT:
				return 1;
			case STAR_T2_OBJECT:
				return 2;
			case STAR_T3_OBJECT:
				return 3;
			case STAR_T4_OBJECT:
				return 4;
			case STAR_T5_OBJECT:
				return 5;
			case STAR_T6_OBJECT:
				return 6;
			case STAR_T7_OBJECT:
				return 7;
			case STAR_T8_OBJECT:
				return 8;
			case STAR_T9_OBJECT:
				return 9;
			default:
				return -1;
		}
	}

	private void resetStar()
	{
		starObject = null;
		starNpc = null;
		starLocation = null;
		starTier = -1;
		currentlyMiningStar = false;
		estimatedLayerTicks = -1;
	}
}
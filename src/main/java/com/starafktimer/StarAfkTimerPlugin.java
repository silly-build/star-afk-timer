package com.starafktimer;

import com.google.inject.Provides;
import java.awt.event.MouseEvent;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.GameObject;
import net.runelite.api.MenuAction;
import net.runelite.api.MenuEntry;
import net.runelite.api.NPC;
import net.runelite.api.Player;
import net.runelite.api.Point;
import net.runelite.api.Scene;
import net.runelite.api.Tile;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.GameObjectDespawned;
import net.runelite.api.events.GameObjectSpawned;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.NpcDespawned;
import net.runelite.api.events.NpcSpawned;
import net.runelite.client.Notifier;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.input.KeyManager;
import net.runelite.client.input.MouseAdapter;
import net.runelite.client.input.MouseListener;
import net.runelite.client.input.MouseManager;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.overlay.OverlayManager;
import net.runelite.client.util.HotkeyListener;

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
    private static final int CLIENT_TICKS_PER_GAME_TICK = 30;

    @Inject
    private Client client;

    @Inject
    private OverlayManager overlayManager;

    @Inject
    private KeyManager keyManager;

    @Inject
    private MouseManager mouseManager;

    @Inject
    private StarAfkTimerOverlay overlay;

    @Inject
    private StarAfkTimerConfig config;

    @Inject
    private Notifier notifier;

    private GameObject starObject;
    private NPC starNpc;
    private WorldPoint starLocation;
    private int starTier = -1;

    private boolean currentlyMiningStar = false;
    private boolean hotkeyDisabled = false;
    private boolean suppressedByNonStarClick = false;
    private int estimatedLayerTicks = -1;
    private boolean warningSounded = false;

    private final HotkeyListener toggleHotkeyListener = new HotkeyListener(() -> config.toggleHotkey())
    {
        @Override
        public void hotkeyPressed()
        {
            hotkeyDisabled = !hotkeyDisabled;
        }
    };

    private final MouseListener mouseListener = new MouseAdapter()
    {
        @Override
        public MouseEvent mousePressed(MouseEvent mouseEvent)
        {
            if (mouseEvent.getButton() != MouseEvent.BUTTON1)
            {
                return mouseEvent;
            }

            handleLeftClick();

            return mouseEvent;
        }
    };

    @Provides
    StarAfkTimerConfig provideConfig(ConfigManager configManager)
    {
        return configManager.getConfig(StarAfkTimerConfig.class);
    }

    @Override
    protected void startUp()
    {
        overlayManager.add(overlay);
        keyManager.registerKeyListener(toggleHotkeyListener);
        mouseManager.registerMouseListener(mouseListener);

        hotkeyDisabled = false;
        suppressedByNonStarClick = false;
        resetStar();
    }

    @Override
    protected void shutDown()
    {
        mouseManager.unregisterMouseListener(mouseListener);
        keyManager.unregisterKeyListener(toggleHotkeyListener);
        overlayManager.remove(overlay);

        hotkeyDisabled = false;
        suppressedByNonStarClick = false;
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
            suppressedByNonStarClick = false;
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
            suppressedByNonStarClick = false;
            return;
        }

        boolean miningNow = isLikelyMining(player) && isNearStar(player.getWorldLocation());

        if (!miningNow)
        {
            suppressedByNonStarClick = false;
        }

        currentlyMiningStar = miningNow;

        updateLayerTimerFromHealth();
        checkLayerWarning();
    }

    boolean shouldRenderOverlay()
    {
        if (!config.enabled())
        {
            return false;
        }

        if (hotkeyDisabled)
        {
            return false;
        }

        if (suppressedByNonStarClick)
        {
            return false;
        }

        if (starLocation == null && starObject == null)
        {
            return false;
        }

        if (!currentlyMiningStar)
        {
            return false;
        }

        return !isOverlaySuppressedByMouse();
    }

    int getStarTier()
    {
        return starTier;
    }

    int getEstimatedLayerTicks()
    {
        return estimatedLayerTicks;
    }

    private void handleLeftClick()
    {
        if (!config.hideOnNonStarClick())
        {
            return;
        }

        if (!config.enabled() || hotkeyDisabled)
        {
            return;
        }

        if (starLocation == null && starObject == null)
        {
            suppressedByNonStarClick = false;
            return;
        }

        MenuEntry[] entries = client.getMenuEntries();

        if (menuContainsStar(entries))
        {
            suppressedByNonStarClick = false;
            return;
        }

        if (currentlyMiningStar)
        {
            suppressedByNonStarClick = true;
        }
    }

    private boolean menuContainsStar(MenuEntry[] entries)
    {
        if (entries == null)
        {
            return false;
        }

        for (MenuEntry entry : entries)
        {
            if (isStarMenuEntry(entry))
            {
                return true;
            }
        }

        return false;
    }

    private boolean isStarMenuEntry(MenuEntry entry)
    {
        if (entry == null)
        {
            return false;
        }

        if (isStarGameObjectAction(entry.getType(), entry.getIdentifier()))
        {
            return true;
        }

        return targetLooksLikeShootingStar(entry.getTarget());
    }

    @SuppressWarnings("deprecation")
    private boolean isStarGameObjectAction(MenuAction action, int identifier)
    {
        if (action == null)
        {
            return false;
        }

        switch (action)
        {
            case GAME_OBJECT_FIRST_OPTION:
            case GAME_OBJECT_SECOND_OPTION:
            case GAME_OBJECT_THIRD_OPTION:
            case GAME_OBJECT_FOURTH_OPTION:
            case GAME_OBJECT_FIFTH_OPTION:
            case WIDGET_TARGET_ON_GAME_OBJECT:
            case ITEM_USE_ON_GAME_OBJECT:
                return getTier(identifier) > 0;
            default:
                return false;
        }
    }

    private boolean targetLooksLikeShootingStar(String target)
    {
        if (target == null)
        {
            return false;
        }

        return target.toLowerCase().contains("shooting star");
    }

    private boolean isOverlaySuppressedByMouse()
    {
        if (config.disableOnHover() && isMouseOverCanvas())
        {
            return true;
        }

        if (config.hideOnMouseMovement())
        {
            int requiredClientIdleTicks = config.mouseIdleGameTicks() * CLIENT_TICKS_PER_GAME_TICK;
            return client.getMouseIdleTicks() < requiredClientIdleTicks;
        }

        return false;
    }

    private boolean isMouseOverCanvas()
    {
        Point mousePosition = client.getMouseCanvasPosition();

        if (mousePosition == null)
        {
            return false;
        }

        int x = mousePosition.getX();
        int y = mousePosition.getY();

        return x >= 0
                && y >= 0
                && x < client.getCanvasWidth()
                && y < client.getCanvasHeight();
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
            suppressedByNonStarClick = false;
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

    private void checkLayerWarning()
    {
        if (!config.playSound() || estimatedLayerTicks < 0)
        {
            warningSounded = false;
            return;
        }

        int warningTicks = (int) Math.round(config.warningSeconds() / 0.6);

        if (estimatedLayerTicks <= warningTicks)
        {
            if (!warningSounded)
            {
                notifier.notify("Star layer ending soon!");
                warningSounded = true;
            }
        }
        else
        {
            warningSounded = false;
        }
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
        suppressedByNonStarClick = false;
        estimatedLayerTicks = -1;
        warningSounded = false;
    }
}

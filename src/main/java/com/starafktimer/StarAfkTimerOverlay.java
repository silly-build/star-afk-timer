package com.starafktimer;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import javax.inject.Inject;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.OverlayPriority;

public class StarAfkTimerOverlay extends Overlay
{
    private final StarAfkTimerPlugin plugin;
    private final StarAfkTimerConfig config;

    @Inject
    StarAfkTimerOverlay(StarAfkTimerPlugin plugin, StarAfkTimerConfig config)
    {
        this.plugin = plugin;
        this.config = config;

        setPosition(OverlayPosition.DYNAMIC);
        setLayer(OverlayLayer.ALWAYS_ON_TOP);
        setPriority(OverlayPriority.HIGHEST);
    }

    @Override
    public Dimension render(Graphics2D graphics)
    {
        if (!plugin.shouldRenderOverlay())
        {
            return null;
        }

        Dimension canvasSize = graphics.getClipBounds().getSize();

        Color baseColor = config.overlayColor();
        int alpha = Math.max(0, Math.min(255, config.overlayOpacity()));
        Color finalOverlayColor = new Color(
                baseColor.getRed(),
                baseColor.getGreen(),
                baseColor.getBlue(),
                alpha
        );

        graphics.setColor(finalOverlayColor);
        graphics.fillRect(0, 0, canvasSize.width, canvasSize.height);

        String mainText = getMainText();
        String tierText = getTierText();

        Font originalFont = graphics.getFont();

        graphics.setFont(new Font("SansSerif", Font.BOLD, 34));
        drawCenteredText(graphics, mainText, canvasSize.width, canvasSize.height / 2 - 6);

        graphics.setFont(new Font("SansSerif", Font.BOLD, 22));
        drawCenteredText(graphics, tierText, canvasSize.width, canvasSize.height / 2 + 28);

        graphics.setFont(originalFont);
        return null;
    }

    private String getMainText()
    {
        if (plugin.getEstimatedLayerTicks() >= 0)
        {
            return formatTicks(plugin.getEstimatedLayerTicks()) + " Remaining";
        }

        return "Estimating...";
    }

    private String getTierText()
    {
        if (plugin.getStarTier() > 0)
        {
            return "T" + plugin.getStarTier();
        }

        return "";
    }

    private void drawCenteredText(Graphics2D graphics, String text, int canvasWidth, int y)
    {
        FontMetrics metrics = graphics.getFontMetrics();
        int x = (canvasWidth - metrics.stringWidth(text)) / 2;

        graphics.setColor(Color.BLACK);
        graphics.drawString(text, x + 2, y + 2);

        graphics.setColor(Color.WHITE);
        graphics.drawString(text, x, y);
    }

    private String formatTicks(int ticks)
    {
        int totalSeconds = (int) Math.round(ticks * 0.6);
        int minutes = totalSeconds / 60;
        int seconds = totalSeconds % 60;
        return String.format("%d:%02d", minutes, seconds);
    }
}
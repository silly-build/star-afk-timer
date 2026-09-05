package com.starafktimer;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.widgets.Widget;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.OverlayPriority;

public class StarAfkTimerOverlay extends Overlay
{
    private static final double SECONDS_PER_GAME_TICK = 0.6;

    private static final int EDGE_MARGIN = 20;
    private static final int TEXT_LINE_GAP = 4;
    private static final double TIER_FONT_RATIO = 22.0 / 34.0;

    private static final double SPEC_ORB_DIAMETER = 26.0;
    private static final int SPEC_ORB_X_OFFSET = 27;
    private static final int SPEC_ORB_PADDING = 2;

    private static final int SPEC_TEXT_WIDTH = 33;
    private static final int SPEC_TEXT_HEIGHT = 22;
    private static final int SPEC_TEXT_PADDING = 2;
    private static final int SPEC_TEXT_ARC = 8;

    private final Client client;
    private final StarAfkTimerPlugin plugin;
    private final StarAfkTimerConfig config;

    @Inject
    StarAfkTimerOverlay(Client client, StarAfkTimerPlugin plugin, StarAfkTimerConfig config)
    {
        this.client = client;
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

        Color overlayColor = getOverlayColor();

        if (overlayColor.getAlpha() > 0)
        {
            drawDimOverlay(graphics, canvasSize, overlayColor);
        }

        String mainText = getMainText();
        String tierText = getTierText();
        boolean hasTierText = tierText != null && !tierText.isEmpty();

        Font originalFont = graphics.getFont();

        int mainFontSize = Math.max(1, config.timerFontSize());
        int tierFontSize = Math.max(1, (int) Math.round(mainFontSize * TIER_FONT_RATIO));

        Font mainFont = new Font("SansSerif", Font.BOLD, mainFontSize);
        Font tierFont = new Font("SansSerif", Font.BOLD, tierFontSize);

        FontMetrics mainMetrics = graphics.getFontMetrics(mainFont);
        FontMetrics tierMetrics = hasTierText ? graphics.getFontMetrics(tierFont) : null;

        int mainTextHeight = mainMetrics.getAscent() + mainMetrics.getDescent();
        int tierTextHeight = hasTierText ? tierMetrics.getAscent() + tierMetrics.getDescent() : 0;
        int lineGap = hasTierText ? TEXT_LINE_GAP : 0;

        int blockWidth = Math.max(
                mainMetrics.stringWidth(mainText),
                hasTierText ? tierMetrics.stringWidth(tierText) : 0
        );
        int blockHeight = mainTextHeight + lineGap + tierTextHeight;

        Point origin = computeBlockOrigin(config.timerPosition(), canvasSize, blockWidth, blockHeight);

        int mainBaselineY = origin.y + mainMetrics.getAscent();
        graphics.setFont(mainFont);
        drawCenteredText(graphics, mainText, origin.x, blockWidth, mainBaselineY);

        if (hasTierText)
        {
            int tierBaselineY = mainBaselineY + mainMetrics.getDescent() + lineGap + tierMetrics.getAscent();
            graphics.setFont(tierFont);
            drawCenteredText(graphics, tierText, origin.x, blockWidth, tierBaselineY);
        }

        graphics.setFont(originalFont);
        return null;
    }

    private Point computeBlockOrigin(TimerPosition position, Dimension canvasSize, int blockWidth, int blockHeight)
    {
        int x;
        int y;

        switch (position)
        {
            case NORTH_WEST:
            case WEST:
            case SOUTH_WEST:
                x = EDGE_MARGIN;
                break;
            case NORTH_EAST:
            case EAST:
            case SOUTH_EAST:
                x = canvasSize.width - blockWidth - EDGE_MARGIN;
                break;
            default:
                x = (canvasSize.width - blockWidth) / 2;
                break;
        }

        switch (position)
        {
            case NORTH_WEST:
            case NORTH:
            case NORTH_EAST:
                y = EDGE_MARGIN;
                break;
            case SOUTH_WEST:
            case SOUTH:
            case SOUTH_EAST:
                y = canvasSize.height - blockHeight - EDGE_MARGIN;
                break;
            default:
                y = (canvasSize.height - blockHeight) / 2;
                break;
        }

        return new Point(x, y);
    }

    private Color getOverlayColor()
    {
        Color baseColor = config.overlayColor();
        int alpha = Math.max(0, Math.min(255, config.overlayOpacity()));

        return new Color(
                baseColor.getRed(),
                baseColor.getGreen(),
                baseColor.getBlue(),
                alpha
        );
    }

    private void drawDimOverlay(Graphics2D graphics, Dimension canvasSize, Color overlayColor)
    {
        Area overlayArea = new Area(new Rectangle(0, 0, canvasSize.width, canvasSize.height));

        if (config.showChatbox())
        {
            subtractWidgetBounds(overlayArea, InterfaceID.Chatbox.UNIVERSE, 0);
            subtractWidgetBounds(overlayArea, InterfaceID.Chatbox.CHATAREA, 0);
            subtractWidgetBounds(overlayArea, InterfaceID.ToplevelOsrsStretch.CHAT_CONTAINER, 0);
            subtractWidgetBounds(overlayArea, InterfaceID.ToplevelPreEoc.CHAT_CONTAINER, 0);
        }

        if (config.showSpecialAttackOrb())
        {
            subtractSpecialAttackOrbAndText(overlayArea);
        }

        graphics.setColor(overlayColor);
        graphics.fill(overlayArea);
    }

    private void subtractWidgetBounds(Area overlayArea, int componentId, int padding)
    {
        Widget widget = client.getWidget(componentId);

        if (widget == null || widget.isHidden())
        {
            return;
        }

        Rectangle bounds = widget.getBounds();

        if (bounds == null || bounds.width <= 0 || bounds.height <= 0)
        {
            return;
        }

        Rectangle paddedBounds = new Rectangle(
                bounds.x - padding,
                bounds.y - padding,
                bounds.width + padding * 2,
                bounds.height + padding * 2
        );

        overlayArea.subtract(new Area(paddedBounds));
    }

    private void subtractSpecialAttackOrbAndText(Area overlayArea)
    {
        Widget widget = client.getWidget(InterfaceID.Orbs.ORB_SPECENERGY);

        if (widget == null || widget.isHidden())
        {
            return;
        }

        Rectangle bounds = widget.getBounds();

        if (bounds == null || bounds.width <= 0 || bounds.height <= 0)
        {
            return;
        }

        subtractSpecialAttackOrbCircle(overlayArea, bounds);
        subtractSpecialAttackTextArea(overlayArea, bounds);
    }

    private void subtractSpecialAttackOrbCircle(Area overlayArea, Rectangle bounds)
    {
        double diameter = SPEC_ORB_DIAMETER + SPEC_ORB_PADDING * 2.0;
        double x = bounds.x + SPEC_ORB_X_OFFSET - SPEC_ORB_PADDING;
        double y = bounds.y + (bounds.height / 2.0 - SPEC_ORB_DIAMETER / 2.0) - SPEC_ORB_PADDING;

        overlayArea.subtract(new Area(new Ellipse2D.Double(x, y, diameter, diameter)));
    }

    private void subtractSpecialAttackTextArea(Area overlayArea, Rectangle bounds)
    {
        double x = bounds.x - SPEC_TEXT_PADDING;
        double y = bounds.y + (bounds.height / 2.0 - SPEC_TEXT_HEIGHT / 2.0) - SPEC_TEXT_PADDING;
        double width = SPEC_TEXT_WIDTH + SPEC_TEXT_PADDING * 2.0;
        double height = SPEC_TEXT_HEIGHT + SPEC_TEXT_PADDING * 2.0;

        overlayArea.subtract(new Area(new RoundRectangle2D.Double(
                x,
                y,
                width,
                height,
                SPEC_TEXT_ARC,
                SPEC_TEXT_ARC
        )));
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

    private void drawCenteredText(Graphics2D graphics, String text, int blockX, int blockWidth, int baselineY)
    {
        if (text == null || text.isEmpty())
        {
            return;
        }

        FontMetrics metrics = graphics.getFontMetrics();
        int x = blockX + (blockWidth - metrics.stringWidth(text)) / 2;

        graphics.setColor(Color.BLACK);
        graphics.drawString(text, x + 2, baselineY + 2);

        graphics.setColor(Color.WHITE);
        graphics.drawString(text, x, baselineY);
    }

    private String formatTicks(int ticks)
    {
        int totalSeconds = (int) Math.round(ticks * SECONDS_PER_GAME_TICK);
        int minutes = totalSeconds / 60;
        int seconds = totalSeconds % 60;
        return String.format("%d:%02d", minutes, seconds);
    }
}

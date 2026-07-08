package com.starafktimer;

import java.awt.Color;
import net.runelite.client.config.Alpha;
import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.Range;

@ConfigGroup("starafktimer")
public interface StarAfkTimerConfig extends Config
{
	@ConfigItem(
			keyName = "enabled",
			name = "Enabled",
			description = "Enable the Shooting Star AFK timer overlay"
	)
	default boolean enabled()
	{
		return true;
	}

	@Alpha
	@ConfigItem(
			keyName = "overlayColor",
			name = "Overlay color",
			description = "Color of the screen overlay"
	)
	default Color overlayColor()
	{
		return new Color(0, 0, 0, 210);
	}

	@Range(
			min = 0,
			max = 255
	)
	@ConfigItem(
			keyName = "overlayOpacity",
			name = "Overlay opacity",
			description = "How strong the overlay appears"
	)
	default int overlayOpacity()
	{
		return 210;
	}
}
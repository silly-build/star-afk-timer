package com.starafktimer;

import java.awt.Color;
import net.runelite.client.config.Alpha;
import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.Keybind;
import net.runelite.client.config.Range;

@ConfigGroup("starafktimer")
public interface StarAfkTimerConfig extends Config
{
	@ConfigItem(
			position = 0,
			keyName = "enabled",
			name = "Enabled",
			description = "Enable the Shooting Star AFK timer overlay"
	)
	default boolean enabled()
	{
		return true;
	}

	@ConfigItem(
			position = 1,
			keyName = "toggleHotkey",
			name = "Toggle hotkey",
			description = "Hotkey to toggle the overlay on or off until pressed again"
	)
	default Keybind toggleHotkey()
	{
		return Keybind.NOT_SET;
	}

	@Alpha
	@ConfigItem(
			position = 2,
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
			position = 3,
			keyName = "overlayOpacity",
			name = "Overlay opacity",
			description = "How strong the overlay appears"
	)
	default int overlayOpacity()
	{
		return 210;
	}

	@ConfigItem(
			position = 4,
			keyName = "showChatbox",
			name = "Show chatbox",
			description = "Leave the chatbox visible through the dim overlay"
	)
	default boolean showChatbox()
	{
		return false;
	}

	@ConfigItem(
			position = 5,
			keyName = "showSpecialAttackOrb",
			name = "Show special attack orb",
			description = "Leave the special attack orb and percentage visible through the dim overlay"
	)
	default boolean showSpecialAttackOrb()
	{
		return false;
	}

	@ConfigItem(
			position = 6,
			keyName = "disableOnHover",
			name = "Disable on hover",
			description = "Hide the overlay while your mouse is over the game canvas"
	)
	default boolean disableOnHover()
	{
		return false;
	}

	@ConfigItem(
			position = 7,
			keyName = "hideOnMouseMovement",
			name = "Hide on mouse movement",
			description = "Hide the overlay after moving your mouse"
	)
	default boolean hideOnMouseMovement()
	{
		return false;
	}

	@Range(
			min = 1,
			max = 100
	)
	@ConfigItem(
			position = 8,
			keyName = "mouseIdleGameTicks",
			name = "Reappear after idle (ticks)",
			description = "How many game ticks your mouse must be idle before the overlay appears again. 1 game tick = 0.6 seconds"
	)
	default int mouseIdleGameTicks()
	{
		return 5;
	}

	@ConfigItem(
			position = 9,
			keyName = "hideOnNonStarClick",
			name = "Hide on non-star click",
			description = "Hide the overlay when left-clicking anything other than the current Shooting Star. Click the star again to show it"
	)
	default boolean hideOnNonStarClick()
	{
		return false;
	}

	@ConfigItem(
			position = 10,
			keyName = "playSound",
			name = "Play sound near layer end",
			description = "Plays a notification sound shortly before the current star layer completes"
	)
	default boolean playSound()
	{
		return false;
	}

	@Range(
			min = 5,
			max = 120
	)
	@ConfigItem(
			position = 11,
			keyName = "warningSeconds",
			name = "Warning threshold (seconds)",
			description = "How many seconds before layer completion to play the sound"
	)
	default int warningSeconds()
	{
		return 30;
	}

	@ConfigItem(
			position = 12,
			keyName = "timerPosition",
			name = "Timer position",
			description = "Where on the screen to display the timer text"
	)
	default TimerPosition timerPosition()
	{
		return TimerPosition.CENTER;
	}

	@Range(
			min = 10,
			max = 72
	)
	@ConfigItem(
			position = 13,
			keyName = "timerFontSize",
			name = "Timer font size",
			description = "Size of the main timer text. The layer/tier text scales with it"
	)
	default int timerFontSize()
	{
		return 34;
	}
}

package com.starafktimer;

public enum TimerPosition
{
	NORTH_WEST("North West"),
	NORTH("North"),
	NORTH_EAST("North East"),
	WEST("West"),
	CENTER("Center"),
	EAST("East"),
	SOUTH_WEST("South West"),
	SOUTH("South"),
	SOUTH_EAST("South East");

	private final String name;

	TimerPosition(String name)
	{
		this.name = name;
	}

	@Override
	public String toString()
	{
		return name;
	}
}

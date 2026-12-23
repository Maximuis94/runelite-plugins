/*
 * Copyright (c) 2026, maximuis94 <https://github.com/maximuis94>
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are met:
 *
 * 1. Redistributions of source code must retain the above copyright notice, this
 *    list of conditions and the following disclaimer.
 * 2. Redistributions in binary form must reproduce the above copyright notice,
 *    this list of conditions and the following disclaimer in the documentation
 *    and/or other materials provided with the distribution.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS" AND
 * ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE IMPLIED
 * WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE
 * DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNER OR CONTRIBUTORS BE LIABLE FOR
 * ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES
 * (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES;
 * LOSS OF USE, DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND
 * ON ANY THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT
 * (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS
 * SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */

package com.activitycounter.listeners.conditional;

import static com.activitycounter.PluginConstants.CONFIG_KEY_ACTIVITY_GROUP_SQIRK;
import static com.activitycounter.PluginConstants.INVENTORY_ID;
import static com.activitycounter.PluginConstants.RegionID.SORCERESS_GARDEN;
import static com.activitycounter.PluginConstants.SoundID.IRON_DOOR_OPEN;
import static com.activitycounter.PluginConstants.SoundID.SQIRK_FRUIT_PICKED;
import com.activitycounter.listeners.AbstractListenerLeaf;
import com.activitycounter.listeners.PreprocessedChatListener;
import com.activitycounter.models.Session;
import com.activitycounter.models.TrackedActivity;
import java.util.Arrays;
import javax.inject.Singleton;
import net.runelite.api.ChatMessageType;
import net.runelite.api.ItemContainer;
import net.runelite.api.Player;
import net.runelite.api.coords.WorldPoint;
import net.runelite.api.events.AreaSoundEffectPlayed;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.ItemContainerChanged;
import net.runelite.api.events.SoundEffectPlayed;
import net.runelite.client.eventbus.Subscribe;

/**
 * Counts Sq'irk fruit, herbs, juice, and elemental catches in the Sorceress' Garden.
 * Fruit and juice require an action signal confirmed by a positive inventory delta.
 */
@Singleton
public class SqirkListener extends AbstractListenerLeaf implements PreprocessedChatListener
{
	private static final String FRUIT_MESSAGE =
		"An elemental force emanating from the garden teleports you away.";
	private static final String HERB_START_MESSAGE = "You bend down to pick some herbs.";
	private static final String ELEMENTAL_CAUGHT_MESSAGE =
		"You've been spotted by an elemental and teleported out of its garden.";
	private static final String JUICE_MESSAGE_SUFFIX = "sq'irks into an empty glass.";

	private static final int CONFIRMATION_WINDOW_TICKS = 2;
	private static final int CENTRAL_MIN_X = 2904;
	private static final int CENTRAL_MAX_X = 2919;
	private static final int CENTRAL_MIN_Y = 5464;
	private static final int CENTRAL_MAX_Y = 5479;
	private static final int SEASON_COUNT = Season.values().length;

	private static final TrackedActivity[] MANAGED_ACTIVITIES = {
		TrackedActivity.SQIRK_SPRING_PICKED,
		TrackedActivity.SQIRK_SUMMER_PICKED,
		TrackedActivity.SQIRK_AUTUMN_PICKED,
		TrackedActivity.SQIRK_WINTER_PICKED,
		TrackedActivity.SQIRK_SPRING_JUICE_MADE,
		TrackedActivity.SQIRK_SUMMER_JUICE_MADE,
		TrackedActivity.SQIRK_AUTUMN_JUICE_MADE,
		TrackedActivity.SQIRK_WINTER_JUICE_MADE,
		TrackedActivity.SQIRK_ELEMENTAL_CATCHES,
		TrackedActivity.SQIRK_HERBS_PICKED
	};

	private final int[] previousFruitCounts = new int[SEASON_COUNT];
	private final int[] previousJuiceCounts = new int[SEASON_COUNT];
	private final int[] recentFruitGainTicks = new int[SEASON_COUNT];

	private boolean inventoryInitialized;
	private int observedRegionId = -1;
	private int gardenExitTick = -1;
	private Season activeGarden;
	private Season lastGardenEntered;

	private int fruitActionTick = -1;
	private int lastFruitConfirmationTick = -1;
	private Season pendingFruitGarden;

	private int juiceMessageTick = -1;
	private Season pendingJuiceSeason;

	@Override
	protected String getActivityGroupConfigKey()
	{
		return CONFIG_KEY_ACTIVITY_GROUP_SQIRK;
	}

	@Override
	protected TrackedActivity[] getManagedActivities()
	{
		return MANAGED_ACTIVITIES;
	}

	@Override
	public boolean isEnabled()
	{
		return config.enableSqirkListener() && super.isEnabled();
	}

	@Override
	public boolean onPreprocessedChatMessage(String message, ChatMessageType type, int regionId)
	{
		if (!isSupportedChatType(type))
		{
			return false;
		}

		clearActiveGardenInCentralArea();
		if (!updateRegion(regionId) || message == null)
		{
			return false;
		}

		if (message.equals(HERB_START_MESSAGE))
		{
			incrementIfVisible(TrackedActivity.SQIRK_HERBS_PICKED);
			return true;
		}
		if (message.equals(ELEMENTAL_CAUGHT_MESSAGE))
		{
			incrementIfVisible(TrackedActivity.SQIRK_ELEMENTAL_CATCHES);
			return true;
		}
		if (message.equals(FRUIT_MESSAGE))
		{
			armFruitAction();
			return true;
		}
		if (message.endsWith(JUICE_MESSAGE_SUFFIX))
		{
			armJuiceAction(message);
			return true;
		}
		return false;
	}

	private static boolean isSupportedChatType(ChatMessageType type)
	{
		return type == ChatMessageType.GAMEMESSAGE || type == ChatMessageType.SPAM;
	}

	private void incrementIfVisible(TrackedActivity activity)
	{
		if (configListener.isKcVisible(activity))
		{
			plugin.increaseCountByOne(activity.getId());
		}
	}

	private void armFruitAction()
	{
		int currentTick = client.getTickCount();
		if (isWithinConfirmationWindow(lastFruitConfirmationTick, currentTick))
		{
			// The chat and sound for one pick may arrive separately, including after the inventory event.
			return;
		}

		pendingFruitGarden = activeGarden != null ? activeGarden : lastGardenEntered;
		if (!claimRecentFruitGain(currentTick))
		{
			fruitActionTick = currentTick;
		}
	}

	private boolean claimRecentFruitGain(int currentTick)
	{
		for (Season season : Season.values())
		{
			int index = season.ordinal();
			if (matchesPendingSeason(pendingFruitGarden, season) && recentFruitGainTicks[index] == currentTick)
			{
				confirmFruitPick(season, currentTick);
				return true;
			}
		}
		return false;
	}

	private void confirmFruitPick(Season season, int currentTick)
	{
		incrementIfVisible(season.fruitActivity);
		clearPendingFruitAction();
		lastFruitConfirmationTick = currentTick;
		Arrays.fill(recentFruitGainTicks, -1);
	}

	private void clearPendingFruitAction()
	{
		fruitActionTick = -1;
		pendingFruitGarden = null;
	}

	private void armJuiceAction(String message)
	{
		clearPendingJuiceAction();
		juiceMessageTick = client.getTickCount();

		for (Season season : Season.values())
		{
			if (!message.endsWith(season.juiceMessageEnding))
			{
				continue;
			}

			if (message.endsWith(season.expectedJuiceMessageEnding))
			{
				pendingJuiceSeason = season;
			}
			else
			{
				// A recognizable season with an impossible fruit quantity is not a valid crafting action.
				clearPendingJuiceAction();
			}
			return;
		}
	}

	private void clearPendingJuiceAction()
	{
		juiceMessageTick = -1;
		pendingJuiceSeason = null;
	}

	private static boolean matchesPendingSeason(Season pendingSeason, Season season)
	{
		return pendingSeason == null || pendingSeason == season;
	}

	@Subscribe
	public void onSoundEffectPlayed(SoundEffectPlayed event)
	{
		handleSoundEffect(event.getSoundId());
	}

	@Subscribe
	public void onAreaSoundEffectPlayed(AreaSoundEffectPlayed event)
	{
		handleSoundEffect(event.getSoundId());
	}

	private void handleSoundEffect(int soundId)
	{
		clearActiveGardenInCentralArea();
		if (soundId == IRON_DOOR_OPEN)
		{
			updateGardenEntrance();
			return;
		}

		if (soundId == SQIRK_FRUIT_PICKED
			&& plugin.hasActiveSession() && client.getLocalPlayer() != null && updateRegion(getCurrentRegionId()))
		{
			armFruitAction();
		}
	}

	private void updateGardenEntrance()
	{
		Season entrance = Season.fromEntrance(getLocalPlayerLocation());
		activeGarden = entrance;
		if (entrance != null)
		{
			lastGardenEntered = entrance;
		}
		// Any other tile clears only the active garden; retain the last known season.
	}

	private void clearActiveGardenInCentralArea()
	{
		if (isCentralArea(getLocalPlayerLocation()))
		{
			activeGarden = null;
		}
	}

	private static boolean isCentralArea(WorldPoint location)
	{
		return location != null
			&& location.getX() >= CENTRAL_MIN_X && location.getX() <= CENTRAL_MAX_X
			&& location.getY() >= CENTRAL_MIN_Y && location.getY() <= CENTRAL_MAX_Y;
	}

	@Subscribe
	public void onItemContainerChanged(ItemContainerChanged event)
	{
		clearActiveGardenInCentralArea();
		if (event.getContainerId() != INVENTORY_ID || !updateRegion(getCurrentRegionId()))
		{
			return;
		}
		if (!plugin.hasActiveSession())
		{
			resetTrackingState();
			return;
		}

		ItemContainer container = event.getItemContainer();
		if (container == null)
		{
			inventoryInitialized = false;
			return;
		}

		int[] fruitCounts = new int[SEASON_COUNT];
		int[] juiceCounts = new int[SEASON_COUNT];
		readInventoryCounts(container, fruitCounts, juiceCounts);
		if (!inventoryInitialized)
		{
			storeInventoryBaseline(fruitCounts, juiceCounts);
			return;
		}

		int currentTick = client.getTickCount();
		for (Season season : Season.values())
		{
			int index = season.ordinal();
			processInventoryDeltas(
				season,
				fruitCounts[index] - previousFruitCounts[index],
				juiceCounts[index] - previousJuiceCounts[index],
				currentTick);
		}
		storeInventoryBaseline(fruitCounts, juiceCounts);
	}

	private void processInventoryDeltas(Season season, int fruitDelta, int juiceDelta, int currentTick)
	{
		if (fruitDelta > 0)
		{
			if (fruitActionTick >= 0 && matchesPendingSeason(pendingFruitGarden, season))
			{
				confirmFruitPick(season, currentTick);
			}
			else
			{
				// RuneLite may publish the inventory change before the chat or sound event in the same tick.
				recentFruitGainTicks[season.ordinal()] = currentTick;
			}
		}

		if (juiceDelta > 0 && juiceMessageTick >= 0 && matchesPendingSeason(pendingJuiceSeason, season))
		{
			incrementIfVisible(season.juiceActivity);
			clearPendingJuiceAction();
		}
	}

	@Subscribe
	public void onGameTick(GameTick event)
	{
		clearActiveGardenInCentralArea();
		if (!updateRegion(getCurrentRegionId()))
		{
			return;
		}
		if (!plugin.hasActiveSession())
		{
			resetTrackingState();
		}
	}

	private WorldPoint getLocalPlayerLocation()
	{
		Player localPlayer = client.getLocalPlayer();
		return localPlayer != null ? localPlayer.getWorldLocation() : null;
	}

	private int getCurrentRegionId()
	{
		WorldPoint location = getLocalPlayerLocation();
		return location != null ? location.getRegionID() : -1;
	}

	private boolean updateRegion(int regionId)
	{
		int currentTick = client.getTickCount();
		expirePendingActions(currentTick);

		if (regionId != observedRegionId)
		{
			int previousRegionId = observedRegionId;
			observedRegionId = regionId;
			if (previousRegionId == SORCERESS_GARDEN && regionId != SORCERESS_GARDEN)
			{
				gardenExitTick = currentTick;
			}
			else if (regionId == SORCERESS_GARDEN)
			{
				gardenExitTick = -1;
				if (!hasPendingAction())
				{
					resetTrackingState();
					initializeInventoryBaseline();
				}
			}
		}

		boolean hasPendingAction = hasPendingAction();
		boolean recentGardenExit = isRecentGardenExit(currentTick);
		if (regionId != SORCERESS_GARDEN && !hasPendingAction && !recentGardenExit)
		{
			resetTrackingState();
		}
		return regionId == SORCERESS_GARDEN || hasPendingAction || recentGardenExit;
	}

	private boolean hasPendingAction()
	{
		if (fruitActionTick >= 0 || juiceMessageTick >= 0)
		{
			return true;
		}
		for (int gainTick : recentFruitGainTicks)
		{
			if (gainTick >= 0)
			{
				return true;
			}
		}
		return false;
	}

	private boolean isRecentGardenExit(int currentTick)
	{
		return isWithinConfirmationWindow(gardenExitTick, currentTick);
	}

	private void expirePendingActions(int currentTick)
	{
		if (!isWithinConfirmationWindow(fruitActionTick, currentTick))
		{
			clearPendingFruitAction();
		}
		if (!isWithinConfirmationWindow(juiceMessageTick, currentTick))
		{
			clearPendingJuiceAction();
		}
		for (int i = 0; i < recentFruitGainTicks.length; i++)
		{
			if (recentFruitGainTicks[i] >= 0 && recentFruitGainTicks[i] != currentTick)
			{
				recentFruitGainTicks[i] = -1;
			}
		}
	}

	private static boolean isWithinConfirmationWindow(int eventTick, int currentTick)
	{
		if (eventTick < 0)
		{
			return false;
		}
		int elapsedTicks = currentTick - eventTick;
		return elapsedTicks >= 0 && elapsedTicks <= CONFIRMATION_WINDOW_TICKS;
	}

	private static void readInventoryCounts(ItemContainer container, int[] fruitCounts, int[] juiceCounts)
	{
		for (Season season : Season.values())
		{
			fruitCounts[season.ordinal()] = container.count(season.fruitItemId);
			juiceCounts[season.ordinal()] = container.count(season.juiceItemId);
		}
	}

	private void initializeInventoryBaseline()
	{
		ItemContainer container = client.getItemContainer(INVENTORY_ID);
		if (container == null)
		{
			inventoryInitialized = false;
			return;
		}

		int[] fruitCounts = new int[SEASON_COUNT];
		int[] juiceCounts = new int[SEASON_COUNT];
		readInventoryCounts(container, fruitCounts, juiceCounts);
		storeInventoryBaseline(fruitCounts, juiceCounts);
	}

	private void storeInventoryBaseline(int[] fruitCounts, int[] juiceCounts)
	{
		System.arraycopy(fruitCounts, 0, previousFruitCounts, 0, fruitCounts.length);
		System.arraycopy(juiceCounts, 0, previousJuiceCounts, 0, juiceCounts.length);
		inventoryInitialized = true;
	}

	private void resetTrackingState()
	{
		inventoryInitialized = false;
		clearPendingFruitAction();
		clearPendingJuiceAction();
		Arrays.fill(recentFruitGainTicks, -1);
	}

	private void resetLifecycleTracking()
	{
		resetTrackingState();
		lastFruitConfirmationTick = -1;
		gardenExitTick = -1;
	}

	@Override
	public void onSessionStarted(Session session)
	{
		super.onSessionStarted(session);
		resetLifecycleTracking();
		if (getCurrentRegionId() == SORCERESS_GARDEN)
		{
			initializeInventoryBaseline();
		}
	}

	@Override
	public void onSessionStopped(Session session)
	{
		super.onSessionStopped(session);
		resetLifecycleTracking();
	}

	@Override
	protected void onRegistered()
	{
		observedRegionId = -1;
		resetLifecycleTracking();
		updateRegion(getCurrentRegionId());
	}

	@Override
	protected void onUnregistered()
	{
		observedRegionId = -1;
		resetLifecycleTracking();
		activeGarden = null;
		lastGardenEntered = null;
	}

	private enum Season
	{
		SPRING(10844, 10848, 4, "spring", 2921, 5473, TrackedActivity.SQIRK_SPRING_PICKED,
			TrackedActivity.SQIRK_SPRING_JUICE_MADE),
		SUMMER(10845, 10849, 2, "summer", 2910, 5481, TrackedActivity.SQIRK_SUMMER_PICKED,
			TrackedActivity.SQIRK_SUMMER_JUICE_MADE),
		AUTUMN(10846, 10850, 3, "autumn", 2913, 5462, TrackedActivity.SQIRK_AUTUMN_PICKED,
			TrackedActivity.SQIRK_AUTUMN_JUICE_MADE),
		WINTER(10847, 10851, 5, "winter", 2902, 5470, TrackedActivity.SQIRK_WINTER_PICKED,
			TrackedActivity.SQIRK_WINTER_JUICE_MADE);

		private final int fruitItemId;
		private final int juiceItemId;
		private final int entranceX;
		private final int entranceY;
		private final String juiceMessageEnding;
		private final String expectedJuiceMessageEnding;
		private final TrackedActivity fruitActivity;
		private final TrackedActivity juiceActivity;

		Season(int fruitItemId, int juiceItemId, int requiredFruitCount, String seasonName, int entranceX, int entranceY,
			TrackedActivity fruitActivity, TrackedActivity juiceActivity)
		{
			this.fruitItemId = fruitItemId;
			this.juiceItemId = juiceItemId;
			this.entranceX = entranceX;
			this.entranceY = entranceY;
			this.juiceMessageEnding = seasonName + " " + JUICE_MESSAGE_SUFFIX;
			this.expectedJuiceMessageEnding = requiredFruitCount + " " + juiceMessageEnding;
			this.fruitActivity = fruitActivity;
			this.juiceActivity = juiceActivity;
		}

		private static Season fromEntrance(WorldPoint location)
		{
			if (location == null)
			{
				return null;
			}
			for (Season season : values())
			{
				if (location.getX() == season.entranceX && location.getY() == season.entranceY)
				{
					return season;
				}
			}
			return null;
		}
	}
}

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

package com.activitycounter.ui;

import com.activitycounter.ActivityCounterPlugin;
import com.activitycounter.listeners.core.ConfigListener;
import com.activitycounter.models.Category;
import com.activitycounter.models.Count;
import com.activitycounter.models.Session;
import com.activitycounter.models.TrackedActivity;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ImageIcon;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.border.EmptyBorder;
import javax.swing.event.PopupMenuEvent;
import javax.swing.event.PopupMenuListener;
import net.runelite.client.ui.ColorScheme;

public class ActivityListPanel extends JPanel
{
	private static final int CATEGORY_SPACING = 15;
	private static final int ROW_SPACING = 5;

	private final ActivityCounterPlugin plugin;
	private final ConfigListener configListener;
	private final ActivityCounterPanel parentPanel;

	private final JPanel listContainer = new JPanel();
	private final Map<Integer, JLabel> countLabels = new LinkedHashMap<>();
	private final Map<Category, JLabel> categoryLabels = new EnumMap<>(Category.class);
	private final Map<Category, ImageIcon> categoryIconCache = new EnumMap<>(Category.class);
	private final Set<Category> pendingCategoryIcons = EnumSet.noneOf(Category.class);

	private Session displayedSession;

	public ActivityListPanel(ActivityCounterPlugin plugin, ConfigListener configListener, ActivityCounterPanel parentPanel)
	{
		this.plugin = plugin;
		this.configListener = configListener;
		this.parentPanel = parentPanel;

		setLayout(new BorderLayout());

		listContainer.setLayout(new BoxLayout(listContainer, BoxLayout.Y_AXIS));
		add(listContainer, BorderLayout.NORTH);
	}

	/**
	 * Rebuilds the list structure. Use this for session, visibility, sorting, and other structural changes.
	 */
	public void updateList(Session sessionToDisplay)
	{
		displayedSession = sessionToDisplay;
		listContainer.removeAll();
		countLabels.clear();
		categoryLabels.clear();

		if (sessionToDisplay != null)
		{
			Map<Category, List<Count>> countsByCategory = getVisibleCountsByCategory(sessionToDisplay);
			boolean isFirstCategory = true;

			for (Category category : getSortedCategories())
			{
				List<Count> categoryKcs = countsByCategory.get(category);
				if (categoryKcs == null || categoryKcs.isEmpty())
				{
					continue;
				}

				if (!isFirstCategory)
				{
					listContainer.add(Box.createRigidArea(new Dimension(0, CATEGORY_SPACING)));
				}
				isFirstCategory = false;

				listContainer.add(buildCategoryHeader(category, categoryKcs));
				listContainer.add(Box.createRigidArea(new Dimension(0, ROW_SPACING)));

				for (int i = 0; i < categoryKcs.size(); i++)
				{
					Count kc = categoryKcs.get(i);
					TrackedActivity activity = TrackedActivity.getByStorageId(kc.getTrackingId());
					listContainer.add(buildActivityRow(kc, activity, sessionToDisplay));

					if (i < categoryKcs.size() - 1)
					{
						listContainer.add(Box.createRigidArea(new Dimension(0, ROW_SPACING)));
					}
				}
			}
		}

		revalidate();
		repaint();
	}

	/**
	 * Updates existing labels without recreating rows. A full rebuild is only needed when the visible structure changed.
	 */
	public void updateCounts(Session sessionToDisplay)
	{
		Map<Category, List<Count>> countsByCategory = getVisibleCountsByCategory(sessionToDisplay);
		List<Count> orderedCounts = flattenCounts(countsByCategory);
		List<Integer> orderedIds = new ArrayList<>(orderedCounts.size());
		for (Count kc : orderedCounts)
		{
			orderedIds.add(kc.getTrackingId());
		}

		if (displayedSession != sessionToDisplay
			|| !orderedIds.equals(new ArrayList<>(countLabels.keySet())))
		{
			updateList(sessionToDisplay);
			return;
		}

		for (Count kc : orderedCounts)
		{
			JLabel countLabel = countLabels.get(kc.getTrackingId());
			if (countLabel != null)
			{
				updateCountLabel(countLabel, kc, sessionToDisplay);
			}
		}
	}

	private Map<Category, List<Count>> getVisibleCountsByCategory(Session sessionToDisplay)
	{
		Map<Category, List<Count>> countsByCategory = new EnumMap<>(Category.class);
		if (sessionToDisplay == null)
		{
			return countsByCategory;
		}

		for (Count kc : plugin.getDisplayKcs(sessionToDisplay))
		{
			Category category = plugin.getActivityCategory(kc.getTrackingId());
			countsByCategory.computeIfAbsent(category, ignored -> new ArrayList<>()).add(kc);
		}

		Comparator<Count> activityOrder = Comparator.comparingInt(kc -> plugin.getActivityOrder(kc.getTrackingId()));
		for (List<Count> counts : countsByCategory.values())
		{
			counts.sort(activityOrder);
		}
		return countsByCategory;
	}

	private List<Category> getSortedCategories()
	{
		return Arrays.stream(Category.values())
			.sorted(Comparator.comparingInt(configListener::getCategorySortOrder))
			.collect(Collectors.toList());
	}

	private List<Count> flattenCounts(Map<Category, List<Count>> countsByCategory)
	{
		List<Count> orderedCounts = new ArrayList<>();
		for (Category category : getSortedCategories())
		{
			List<Count> categoryCounts = countsByCategory.get(category);
			if (categoryCounts != null)
			{
				orderedCounts.addAll(categoryCounts);
			}
		}
		return orderedCounts;
	}

	private JPanel buildCategoryHeader(Category category, List<Count> categoryKcs)
	{
		JPanel categoryHeader = new JPanel(new BorderLayout());
		categoryHeader.setBackground(ColorScheme.DARKER_GRAY_COLOR.darker());
		categoryHeader.setBorder(new EmptyBorder(5, 5, 5, 5));

		JLabel categoryLabel = new JLabel(category.getHeader());
		categoryLabel.setForeground(Color.WHITE);
		categoryLabel.setFont(categoryLabel.getFont().deriveFont(Font.BOLD));
		categoryLabels.put(category, categoryLabel);

		ImageIcon cachedIcon = categoryIconCache.get(category);
		if (cachedIcon != null)
		{
			categoryLabel.setIcon(cachedIcon);
			categoryLabel.setIconTextGap(6);
		}
		else
		{
			loadCategoryIcon(category);
		}

		List<TrackedActivity> activities = categoryKcs.stream()
			.map(kc -> TrackedActivity.getByStorageId(kc.getTrackingId()))
			.filter(Objects::nonNull)
			.collect(Collectors.toList());
		attachHeaderContextMenu(categoryHeader, activities);

		categoryHeader.add(categoryLabel, BorderLayout.WEST);
		return categoryHeader;
	}

	private void loadCategoryIcon(Category category)
	{
		if (category.getIconId() == -1 || pendingCategoryIcons.contains(category))
		{
			return;
		}

		pendingCategoryIcons.add(category);
		plugin.getSpriteManager().getSpriteAsync(category.getIconId(), 0, img -> SwingUiUtils.runOnEdt(() ->
		{
			pendingCategoryIcons.remove(category);
			if (img == null)
			{
				return;
			}

			ImageIcon icon = new ImageIcon(img);
			categoryIconCache.put(category, icon);

			// Apply the result to the current header, which may belong to a newer rebuild.
			JLabel currentLabel = categoryLabels.get(category);
			if (currentLabel != null)
			{
				currentLabel.setIcon(icon);
				currentLabel.setIconTextGap(6);
				currentLabel.revalidate();
				currentLabel.repaint();
			}
		}));
	}

	private JPanel buildActivityRow(Count kc, TrackedActivity activity, Session sessionToDisplay)
	{
		JPanel kcPanel = new JPanel(new BorderLayout());
		kcPanel.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		kcPanel.setBorder(new EmptyBorder(3, 15, 3, 5));
		kcPanel.setToolTipText("Right-click to configure");

		JPopupMenu popupMenu = new JPopupMenu();

		JMenuItem toggleHourlyItem = new JMenuItem(configListener.isHourlyRate(kc.getTrackingId())
			? "Show absolute count"
			: "Show per hour (/hr)");
		toggleHourlyItem.addActionListener(e ->
		{
			if (activity != null)
			{
				configListener.toggleHourlyRate(activity);
				parentPanel.refreshKcContainer();
			}
		});
		popupMenu.add(toggleHourlyItem);

		JMenuItem resetCountItem = new JMenuItem("Reset count to 0");
		resetCountItem.addActionListener(e ->
		{
			int confirm = JOptionPane.showConfirmDialog(
				this,
				"Are you sure you want to reset the count for " + kc.getName() + " to 0?",
				"Reset Count",
				JOptionPane.YES_NO_OPTION,
				JOptionPane.WARNING_MESSAGE
			);

			if (confirm == JOptionPane.YES_OPTION && activity != null)
			{
				plugin.resetActivityCount(sessionToDisplay, activity);
			}
		});
		popupMenu.add(resetCountItem);

		JMenuItem hideItem = new JMenuItem("Hide " + kc.getName());
		hideItem.addActionListener(e ->
		{
			if (activity != null)
			{
				plugin.disableActivity(activity);
			}
		});
		popupMenu.add(hideItem);

		JMenuItem setScoreItem = new JMenuItem("Set score for " + kc.getName());
		setScoreItem.addActionListener(e ->
		{
			if (activity == null)
			{
				return;
			}

			String currentScore = Math.abs(kc.getScore() - Math.round(kc.getScore())) < 0.0001
				? String.valueOf(Math.round(kc.getScore()))
				: String.valueOf(kc.getScore());
			String input = JOptionPane.showInputDialog(this,
				"Enter score per count for " + kc.getName() + " (e.g. 1.5, -0.5):", currentScore);

			if (input == null)
			{
				return;
			}

			try
			{
				float newScore = Float.parseFloat(input.trim());
				plugin.setActivityScore(activity, newScore);
			}
			catch (NumberFormatException ex)
			{
				JOptionPane.showMessageDialog(this, "Invalid number format. Please enter a valid number.", "Error",
					JOptionPane.ERROR_MESSAGE);
			}
		});
		popupMenu.add(setScoreItem);

		JMenuItem setTargetItem = new JMenuItem("Set target count for " + kc.getName());
		setTargetItem.addActionListener(e ->
		{
			if (activity == null)
			{
				return;
			}

			int currentTarget = configListener.getActivityTarget(activity.getId());
			String input = JOptionPane.showInputDialog(this,
				"Enter target count for " + kc.getName() + " (0 disables the target):", currentTarget);
			if (input == null)
			{
				return;
			}

			try
			{
				int newTarget = Integer.parseInt(input.trim());
				if (newTarget < 0)
				{
					JOptionPane.showMessageDialog(this, "The target must be a non-negative whole number.", "Error",
						JOptionPane.ERROR_MESSAGE);
					return;
				}
				configListener.setActivityTarget(activity, newTarget);
				parentPanel.refreshKcContainer();
			}
			catch (NumberFormatException ex)
			{
				JOptionPane.showMessageDialog(this, "Invalid number format. Please enter a whole number.", "Error",
					JOptionPane.ERROR_MESSAGE);
			}
		});
		popupMenu.add(setTargetItem);

		JMenuItem toggleTargetFormatItem = new JMenuItem();
		toggleTargetFormatItem.addActionListener(e ->
		{
			if (activity != null)
			{
				configListener.toggleTargetPercentage(activity);
				parentPanel.refreshKcContainer();
			}
		});
		popupMenu.add(toggleTargetFormatItem);

		JMenuItem pinItem = new JMenuItem();
		JMenuItem moveToTopItem = new JMenuItem("Move to overlay top");

		popupMenu.addPopupMenuListener(new PopupMenuListener()
		{
			@Override
			public void popupMenuWillBecomeVisible(PopupMenuEvent e)
			{
				boolean isPinned = plugin.isActivityPinned(activity);
				pinItem.setText(isPinned ? "Remove from ingame overlay" : "Add to ingame overlay");
				moveToTopItem.setVisible(isPinned);

				boolean hasTarget = activity != null && configListener.getActivityTarget(activity.getId()) > 0;
				toggleTargetFormatItem.setVisible(hasTarget);
				toggleTargetFormatItem.setText(configListener.isTargetPercentage(kc.getTrackingId())
					? "Show target progress as current / target"
					: "Show target progress as percentage");
			}

			@Override public void popupMenuWillBecomeInvisible(PopupMenuEvent e) {}
			@Override public void popupMenuCanceled(PopupMenuEvent e) {}
		});

		pinItem.addActionListener(e -> plugin.togglePinnedActivity(activity));
		moveToTopItem.addActionListener(e -> plugin.movePinnedActivityToTop(activity));
		popupMenu.add(pinItem);
		popupMenu.add(moveToTopItem);

		JLabel nameLabel = new JLabel(kc.getName());
		nameLabel.setForeground(Color.WHITE);
		JLabel countLabel = new JLabel();
		countLabels.put(kc.getTrackingId(), countLabel);
		updateCountLabel(countLabel, kc, sessionToDisplay);

		// Make the full row, including its labels, open the same per-activity menu.
		kcPanel.setComponentPopupMenu(popupMenu);
		nameLabel.setComponentPopupMenu(popupMenu);
		countLabel.setComponentPopupMenu(popupMenu);

		kcPanel.add(nameLabel, BorderLayout.WEST);
		kcPanel.add(countLabel, BorderLayout.EAST);
		return kcPanel;
	}

	private void updateCountLabel(JLabel countLabel, Count kc, Session sessionToDisplay)
	{
		int trackingId = kc.getTrackingId();
		int target = configListener.getActivityTarget(trackingId);
		String countDisplay = ActivityCountFormatter.formatActivityCount(
			kc.getSessionKc(),
			sessionToDisplay.getSecondsPassed(),
			configListener.isHourlyRate(trackingId),
			target,
			configListener.isTargetPercentage(trackingId),
			plugin.getConfig().useCompactNotation()
		);
		SwingUiUtils.setTextIfChanged(countLabel, countDisplay);

		Color foreground = target > 0 && kc.getSessionKc() >= target
			? ColorScheme.PROGRESS_COMPLETE_COLOR
			: ColorScheme.BRAND_ORANGE;
		SwingUiUtils.setForegroundIfChanged(countLabel, foreground);

		String tooltip = target > 0
			? "Exact target progress: " + String.format("%,d / %,d", kc.getSessionKc(), target)
			: null;
		SwingUiUtils.setToolTipTextIfChanged(countLabel, tooltip);
	}

	private void attachHeaderContextMenu(JComponent headerComponent, List<TrackedActivity> categoryActivities)
	{
		JPopupMenu popupMenu = new JPopupMenu();
		JMenuItem toggleItem = new JMenuItem();
		popupMenu.add(toggleItem);

		popupMenu.addPopupMenuListener(new PopupMenuListener()
		{
			@Override
			public void popupMenuWillBecomeVisible(PopupMenuEvent e)
			{
				boolean allPinned = categoryActivities.stream().allMatch(plugin::isActivityPinned);
				toggleItem.setText(allPinned ? "Remove all from ingame overlay" : "Add all to ingame overlay");
			}

			@Override public void popupMenuWillBecomeInvisible(PopupMenuEvent e) {}
			@Override public void popupMenuCanceled(PopupMenuEvent e) {}
		});

		toggleItem.addActionListener(e ->
		{
			boolean allPinned = categoryActivities.stream().allMatch(plugin::isActivityPinned);
			if (allPinned)
			{
				plugin.unpinAllActivities(categoryActivities);
			}
			else
			{
				plugin.pinAllActivities(categoryActivities);
			}
		});

		headerComponent.setComponentPopupMenu(popupMenu);
	}
}

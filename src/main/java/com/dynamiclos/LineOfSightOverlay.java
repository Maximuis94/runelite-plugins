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

package com.dynamiclos;

import static com.dynamiclos.PluginConstants.MAX_CONFIGURABLE_RANGE;
import static com.dynamiclos.PluginConstants.MAX_VIRTUAL_NPC_SIZE;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import javax.inject.Inject;
import net.runelite.api.Actor;
import net.runelite.api.Client;
import net.runelite.api.CollisionData;
import net.runelite.api.CollisionDataFlag;
import net.runelite.api.MenuEntry;
import net.runelite.api.NPC;
import net.runelite.api.Perspective;
import net.runelite.api.Player;
import net.runelite.api.Tile;
import net.runelite.api.WorldView;
import net.runelite.api.coords.LocalPoint;
import net.runelite.api.coords.WorldArea;
import net.runelite.api.coords.WorldPoint;
import net.runelite.client.config.Keybind;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;
import net.runelite.client.ui.overlay.outline.ModelOutlineRenderer;

public class LineOfSightOverlay extends Overlay {

	private final Client client;
	private final DynamicLineOfSightConfig config;
	private final ModelOutlineRenderer modelOutlineRenderer;
	private final DynamicLineOfSightPlugin plugin;

	private boolean enabledNpcLos = false;
	private boolean enabledAlwaysShownNpcLos = false;
	private boolean mutualExclusivePlayerNpcLos = false;
	private boolean hotkeyAlwaysHeld = false;
	private Keybind virtualPlayerLosHotkey;

	private Keybind virtualNpcLosHotkey;
	private int virtualNpcSize;
	private int virtualNpcMeleeRange;
	private int virtualNpcRangedRange;
	private int virtualNpcMagicRange;
	private int virtualNpcOtherRange;
	private Color virtualNpcOutlineColor;
	private Color virtualNpcFillColor;
	private float virtualNpcLineWidth;

	private WorldPoint lastVirtualNpcLocation = null;
	private final Map<CombatStyle, Set<WorldPoint>> cachedVirtualNpcTilesByStyle = new EnumMap<>(CombatStyle.class);

	private int activeWeaponRange = 0;
	private int myopiaReduction = 0;
	private boolean isAffectedByMyopia = false;
	private boolean isAffectedByMyopiaRange1 = false;
	private boolean isAffectedByMyopiaRange2 = false;
	private boolean isAffectedByMyopiaRange3 = false;
	private boolean isAffectedByMyopiaRange4 = false;
	private boolean isAffectedByMyopiaRange5 = false;

	private boolean enabledAnyHighlight = false;
	private boolean forceRecalculate = true;

	private boolean enabledActiveWeaponLos;
	private PlayerLosMode activeWeaponLosMode;
	private Color activeWeaponOutlineColor;
	private Color activeWeaponFillColor;
	private float activeRangeLineWidth;
	private boolean enabledHighlightActiveWeaponNpc;

	private boolean enabledMaxRangeLos;
	private PlayerLosMode maxRangeLosMode;
	private Color maxRangeOutlineColor;
	private Color maxRangeFillColor;
	private float maxRangeLineWidth;
	private boolean enabledHighlightMaxRangeNpc;

	private boolean enabledFixed1, enabledFixed1NpcHighlight;
	private PlayerLosMode fixedRange1LosMode;
	private int fixed1Range;
	private Color fixed1OutlineColor, fixed1FillColor;
	private float fixed1LineWidth;

	private boolean enabledFixed2, enabledFixed2NpcHighlight;
	private PlayerLosMode fixedRange2LosMode;
	private int fixed2Range;
	private Color fixed2OutlineColor, fixed2FillColor;
	private float fixed2LineWidth;

	private boolean enabledFixed3, enabledFixed3NpcHighlight;
	private PlayerLosMode fixedRange3LosMode;
	private int fixed3Range;
	private Color fixed3OutlineColor, fixed3FillColor;
	private float fixed3LineWidth;

	private boolean enabledFixed4, enabledFixed4NpcHighlight;
	private PlayerLosMode fixedRange4LosMode;
	private int fixed4Range;
	private Color fixed4OutlineColor, fixed4FillColor;
	private float fixed4LineWidth;

	private boolean enabledFixed5, enabledFixed5NpcHighlight;
	private PlayerLosMode fixedRange5LosMode;
	private int fixed5Range;
	private Color fixed5OutlineColor, fixed5FillColor;
	private float fixed5LineWidth;

	private Color meleeNpcOutlineColor, meleeNpcFillColor;
	private float meleeNpcLineWidth;

	private Color rangedNpcOutlineColor, rangedNpcFillColor;
	private float rangedNpcLineWidth;

	private Color magicNpcOutlineColor, magicNpcFillColor;
	private float magicNpcLineWidth;

	private Color otherNpcOutlineColor, otherNpcFillColor;
	private float otherNpcLineWidth;

	private WorldPoint lastPlayerLocation = null;
	private boolean lastPvpAreaActive = false;
	private int lastCalculatedActiveRange = -1;

	private final Set<WorldPoint> cachedActiveWeaponTiles = new HashSet<>();
	private final Set<WorldPoint> cachedMaxRangeTiles = new HashSet<>();
	private final Set<WorldPoint> cachedFixedRange1Tiles = new HashSet<>();
	private final Set<WorldPoint> cachedFixedRange2Tiles = new HashSet<>();
	private final Set<WorldPoint> cachedFixedRange3Tiles = new HashSet<>();
	private final Set<WorldPoint> cachedFixedRange4Tiles = new HashSet<>();
	private final Set<WorldPoint> cachedFixedRange5Tiles = new HashSet<>();

	private NPC lastHoveredNpc = null;
	private WorldPoint lastHoveredNpcLocation = null;

	private static class NpcLosDef {
		final int range;
		final CombatStyle style;
		final boolean diagonalMelee;

		NpcLosDef(int range, CombatStyle style, boolean diagonalMelee) {
			this.range = range;
			this.style = style;
			this.diagonalMelee = diagonalMelee;
		}
	}

	/**
	 * Helper class used to sort enabled lines of sight by distance descending.
	 * This prevents larger fills from rendering on top of and hiding smaller ranges.
	 */
	private static class RenderLayer implements Comparable<RenderLayer> {
		final int range;
		final Set<WorldPoint> tiles;
		final Color fill;
		final Color outline;
		final float lineWidth;

		RenderLayer(int range, Set<WorldPoint> tiles, Color fill, Color outline, float lineWidth) {
			this.range = range;
			this.tiles = tiles;
			this.fill = fill;
			this.outline = outline;
			this.lineWidth = lineWidth;
		}

		@Override
		public int compareTo(RenderLayer other) {
			return Integer.compare(other.range, this.range); // Descending
		}
	}

	private final Map<String, List<NpcLosDef>> npcLosDefinitionsByName = new HashMap<>();
	private final Map<Integer, List<NpcLosDef>> npcLosDefinitionsById = new HashMap<>();
	private final Map<CombatStyle, Set<WorldPoint>> cachedHoveredNpcTilesByStyle = new EnumMap<>(CombatStyle.class);

	private static class CachedNpcLos {
		final WorldPoint location;
		final Set<WorldPoint> tiles;

		CachedNpcLos(WorldPoint location, Set<WorldPoint> tiles) {
			this.location = location;
			this.tiles = tiles;
		}
	}

	private final Map<String, List<NpcLosDef>> alwaysShownDefinitionsByName = new HashMap<>();
	private final Map<Integer, List<NpcLosDef>> alwaysShownDefinitionsById = new HashMap<>();
	private final Map<NPC, CachedNpcLos> cachedAlwaysShownNpcLos = new ConcurrentHashMap<>();
	private Color alwaysShownNpcOutlineColor, alwaysShownNpcFillColor;
	private float alwaysShownNpcLineWidth;

	@Inject
	public LineOfSightOverlay(Client client, DynamicLineOfSightConfig config, ModelOutlineRenderer modelOutlineRenderer, DynamicLineOfSightPlugin plugin) {
		this.client = client;
		this.config = config;
		this.modelOutlineRenderer = modelOutlineRenderer;
		this.plugin = plugin;
		parseConfigs();
		setPosition(OverlayPosition.DYNAMIC);
		setLayer(OverlayLayer.ABOVE_SCENE);
	}

	public void setActiveAttackRange(int attackRange, boolean affectedByMyopia) {
		activeWeaponRange = attackRange;
		isAffectedByMyopia = affectedByMyopia;
	}

	public void setMyopiaReduction(int myopiaReduction) {
		this.myopiaReduction = myopiaReduction;
		updateFixedRanges();
		forceRecalculate = true;
	}

	private void updateFixedRanges() {
		int range1 = clampConfiguredRange(config.fixedRange1Distance());
		fixed1Range = Math.max(1, range1 - myopiaReduction);
		isAffectedByMyopiaRange1 = fixed1Range < range1;

		int range2 = clampConfiguredRange(config.fixedRange2Distance());
		fixed2Range = Math.max(1, range2 - myopiaReduction);
		isAffectedByMyopiaRange2 = fixed2Range < range2;

		int range3 = clampConfiguredRange(config.fixedRange3Distance());
		fixed3Range = Math.max(1, range3 - myopiaReduction);
		isAffectedByMyopiaRange3 = fixed3Range < range3;

		int range4 = clampConfiguredRange(config.fixedRange4Distance());
		fixed4Range = Math.max(1, range4 - myopiaReduction);
		isAffectedByMyopiaRange4 = fixed4Range < range4;

		int range5 = clampConfiguredRange(config.fixedRange5Distance());
		fixed5Range = Math.max(1, range5 - myopiaReduction);
		isAffectedByMyopiaRange5 = fixed5Range < range5;
	}

	private static int clampConfiguredRange(int range) {
		return Math.max(1, Math.min(range, MAX_CONFIGURABLE_RANGE));
	}

	private static int clampOptionalRange(int range) {
		return Math.max(0, Math.min(range, MAX_CONFIGURABLE_RANGE));
	}

	public void parseConfigs() {
		enabledNpcLos = config.enableNpcLos();
		enabledAlwaysShownNpcLos = config.enableAlwaysShownNpcLos();
		Keybind key = config.npcLosHotkey();
		hotkeyAlwaysHeld = key == null || key.equals(Keybind.NOT_SET);
		virtualPlayerLosHotkey = config.virtualPlayerLosHotkey();

		enabledActiveWeaponLos = config.drawActiveWeaponRange();
		activeWeaponLosMode = config.activeWeaponLosMode();
		activeWeaponOutlineColor = config.activeWeaponOutlineColor();
		activeWeaponFillColor = config.activeWeaponFillColor();
		activeRangeLineWidth = (float) config.activeWeaponLineWidth();
		enabledHighlightActiveWeaponNpc = config.highlightAttackableEnemies();

		enabledMaxRangeLos = config.drawMaxAttackRange();
		maxRangeLosMode = config.maxRangeLosMode();
		mutualExclusivePlayerNpcLos = config.mutualExclusivePlayerNpcLos();
		maxRangeOutlineColor = config.maxRangeOutlineColor();
		maxRangeFillColor = config.maxRangeFillColor();
		maxRangeLineWidth = (float) config.maxRangeLineWidth();
		enabledHighlightMaxRangeNpc = config.highlightEnemiesWithinMaxRange();

		enabledFixed1 = config.drawFixedRange1();
		enabledFixed1NpcHighlight = config.highlightEnemiesWithinFixedRange1();
		fixedRange1LosMode = config.fixedRange1LosMode();
		fixed1OutlineColor = config.fixedRange1OutlineColor();
		fixed1FillColor = config.fixedRange1FillColor();
		fixed1LineWidth = (float) config.fixedRange1LineWidth();

		enabledFixed2 = config.drawFixedRange2();
		enabledFixed2NpcHighlight = config.highlightEnemiesWithinFixedRange2();
		fixedRange2LosMode = config.fixedRange2LosMode();
		fixed2OutlineColor = config.fixedRange2OutlineColor();
		fixed2FillColor = config.fixedRange2FillColor();
		fixed2LineWidth = (float) config.fixedRange2LineWidth();

		enabledFixed3 = config.drawFixedRange3();
		enabledFixed3NpcHighlight = config.highlightEnemiesWithinFixedRange3();
		fixedRange3LosMode = config.fixedRange3LosMode();
		fixed3OutlineColor = config.fixedRange3OutlineColor();
		fixed3FillColor = config.fixedRange3FillColor();
		fixed3LineWidth = (float) config.fixedRange3LineWidth();

		enabledFixed4 = config.drawFixedRange4();
		enabledFixed4NpcHighlight = config.highlightEnemiesWithinFixedRange4();
		fixedRange4LosMode = config.fixedRange4LosMode();
		fixed4OutlineColor = config.fixedRange4OutlineColor();
		fixed4FillColor = config.fixedRange4FillColor();
		fixed4LineWidth = (float) config.fixedRange4LineWidth();

		enabledFixed5 = config.drawFixedRange5();
		enabledFixed5NpcHighlight = config.highlightEnemiesWithinFixedRange5();
		fixedRange5LosMode = config.fixedRange5LosMode();
		fixed5OutlineColor = config.fixedRange5OutlineColor();
		fixed5FillColor = config.fixedRange5FillColor();
		fixed5LineWidth = (float) config.fixedRange5LineWidth();
		updateFixedRanges();

		enabledAnyHighlight = enabledHighlightActiveWeaponNpc || enabledHighlightMaxRangeNpc ||
			enabledFixed1NpcHighlight || enabledFixed2NpcHighlight ||
			enabledFixed3NpcHighlight || enabledFixed4NpcHighlight ||
			enabledFixed5NpcHighlight;

		meleeNpcOutlineColor = config.meleeNpcOutlineColor();
		meleeNpcFillColor = config.meleeNpcFillColor();
		meleeNpcLineWidth = (float) config.meleeNpcLineWidth();

		rangedNpcOutlineColor = config.rangedNpcOutlineColor();
		rangedNpcFillColor = config.rangedNpcFillColor();
		rangedNpcLineWidth = (float) config.rangedNpcLineWidth();

		magicNpcOutlineColor = config.magicNpcOutlineColor();
		magicNpcFillColor = config.magicNpcFillColor();
		magicNpcLineWidth = (float) config.magicNpcLineWidth();

		otherNpcOutlineColor = config.otherNpcOutlineColor();
		otherNpcFillColor = config.otherNpcFillColor();
		otherNpcLineWidth = (float) config.otherNpcLineWidth();

		alwaysShownNpcOutlineColor = config.alwaysShownNpcOutlineColor();
		alwaysShownNpcFillColor = config.alwaysShownNpcFillColor();
		alwaysShownNpcLineWidth = (float) config.alwaysShownNpcLineWidth();

		virtualNpcLosHotkey = config.virtualNpcLosHotkey();
		virtualNpcSize = Math.max(1, Math.min(config.virtualNpcSize(), MAX_VIRTUAL_NPC_SIZE));
		virtualNpcMeleeRange = clampOptionalRange(config.virtualNpcMeleeRange());
		virtualNpcRangedRange = clampOptionalRange(config.virtualNpcRangedRange());
		virtualNpcMagicRange = clampOptionalRange(config.virtualNpcMagicRange());
		virtualNpcOtherRange = clampOptionalRange(config.virtualNpcOtherRange());
		virtualNpcOutlineColor = config.virtualNpcOutlineColor();
		virtualNpcFillColor = config.virtualNpcFillColor();
		virtualNpcLineWidth = (float) config.virtualNpcLineWidth();
		lastVirtualNpcLocation = null;

		forceRecalculate = true;
		parseNpcDefinitions();
	}

	private void parseNpcDefinitions() {
		npcLosDefinitionsByName.clear();
		npcLosDefinitionsById.clear();

		parseNpcConfigString(config.meleeNpcDefs(), CombatStyle.MELEE);
		parseNpcConfigString(config.rangedNpcDefs(), CombatStyle.RANGED);
		parseNpcConfigString(config.magicNpcDefs(), CombatStyle.MAGIC);
		parseNpcConfigString(config.otherNpcDefs(), CombatStyle.OTHER);

		alwaysShownDefinitionsByName.clear();
		alwaysShownDefinitionsById.clear();
		cachedAlwaysShownNpcLos.clear();
		parseNpcConfigString(config.alwaysShownNpcDefs(), CombatStyle.OTHER, alwaysShownDefinitionsByName, alwaysShownDefinitionsById);
	}

	private void parseNpcConfigString(String configValue, CombatStyle style) {
		parseNpcConfigString(configValue, style, npcLosDefinitionsByName, npcLosDefinitionsById);
	}

	/**
	 * Converts the NPC lines of sight definitions from the configurations into a mapping
	 */
	private void parseNpcConfigString(String configValue, CombatStyle style, Map<String, List<NpcLosDef>> definitionsByName, Map<Integer, List<NpcLosDef>> definitionsById) {
		if (configValue == null || configValue.trim().isEmpty()) return;

		String normalizedConfig = configValue.replace("\r\n", "\n").replace(",", "\n");
		String[] entries = normalizedConfig.split("\n");

		for (String entry : entries) {
			if (entry.trim().isEmpty()) continue;

			String[] parts = entry.split("\\|");
			if (parts.length != 2) continue;

			String identifier = parts[0].trim().toLowerCase();
			try {
				String rangeStr = parts[1].trim();
				boolean diagonalMelee = false;

				if (rangeStr.endsWith("*")) {
					diagonalMelee = true;
					rangeStr = rangeStr.substring(0, rangeStr.length() - 1);
				}

				int range = Integer.parseInt(rangeStr);
				if (range < 0 || range > MAX_CONFIGURABLE_RANGE)
				{
					continue;
				}
				NpcLosDef def = new NpcLosDef(range, style, diagonalMelee);

				try {
					int id = Integer.parseInt(identifier);
					definitionsById.computeIfAbsent(id, k -> new ArrayList<>()).add(def);
				} catch (NumberFormatException e) {
					definitionsByName.computeIfAbsent(identifier, k -> new ArrayList<>()).add(def);
				}
			} catch (NumberFormatException ignored) { }
		}
	}

	@Override
	public Dimension render(Graphics2D graphics) {
		Player player = client.getLocalPlayer();

		if (player == null || player.getWorldArea() == null) {
			return null;
		}

		boolean drawNpcLos = enabledNpcLos && !plugin.isNpcLosToggledOff() && (hotkeyAlwaysHeld || plugin.isHotkeyHeld());

		WorldView wv = client.getTopLevelWorldView();
		WorldArea playerArea = player.getWorldArea();
		WorldPoint currentLocation = player.getWorldLocation();

		if (enabledNpcLos && enabledAlwaysShownNpcLos && !plugin.isNpcLosToggledOff()) {
			drawAlwaysShownNpcLos(graphics, wv);
		}

		boolean mutuallyExcludedPlayerLos = false;
		if (drawNpcLos)
		{
			boolean hoveredNpcLosDrawn = drawHoveredNpcLos(graphics, wv);
			if (mutualExclusivePlayerNpcLos && hoveredNpcLosDrawn) {
				mutuallyExcludedPlayerLos = true;
			}
		}

		boolean isVirtualKeyValid = virtualPlayerLosHotkey != null && !virtualPlayerLosHotkey.equals(Keybind.NOT_SET);
		if (isVirtualKeyValid && plugin.isVirtualPlayerLosHotkeyHeld()) {
			Tile hoveredTile = wv.getSelectedSceneTile();

			if (hoveredTile != null && hoveredTile.getWorldLocation() != null) {
				currentLocation = hoveredTile.getWorldLocation();
				playerArea = new WorldArea(currentLocation, 1, 1);
			}
		}

		boolean isVirtualNpcKeyValid = virtualNpcLosHotkey != null && !virtualNpcLosHotkey.equals(Keybind.NOT_SET);
		if (isVirtualNpcKeyValid && plugin.isVirtualNpcLosHotkeyHeld()) {
			Tile hoveredTile = wv.getSelectedSceneTile();

			if (hoveredTile != null && hoveredTile.getWorldLocation() != null) {
				drawVirtualNpcLos(graphics, wv, hoveredTile.getWorldLocation());

				if (mutualExclusivePlayerNpcLos) {
					mutuallyExcludedPlayerLos = true;
				}
			}
		}

		boolean pvpAreaActive = plugin.isPvpAreaActive();
		boolean drawActiveWeaponLos = enabledActiveWeaponLos && activeWeaponLosMode.isActive(pvpAreaActive);
		boolean drawMaxRangeLos = enabledMaxRangeLos && maxRangeLosMode.isActive(pvpAreaActive);
		boolean drawFixed1 = enabledFixed1 && fixedRange1LosMode.isActive(pvpAreaActive);
		boolean drawFixed2 = enabledFixed2 && fixedRange2LosMode.isActive(pvpAreaActive);
		boolean drawFixed3 = enabledFixed3 && fixedRange3LosMode.isActive(pvpAreaActive);
		boolean drawFixed4 = enabledFixed4 && fixedRange4LosMode.isActive(pvpAreaActive);
		boolean drawFixed5 = enabledFixed5 && fixedRange5LosMode.isActive(pvpAreaActive);

		if (!currentLocation.equals(lastPlayerLocation) ||
			activeWeaponRange != lastCalculatedActiveRange ||
			pvpAreaActive != lastPvpAreaActive ||
			forceRecalculate) {

			cachedActiveWeaponTiles.clear();
			cachedMaxRangeTiles.clear();
			cachedFixedRange1Tiles.clear();
			cachedFixedRange2Tiles.clear();
			cachedFixedRange3Tiles.clear();
			cachedFixedRange4Tiles.clear();
			cachedFixedRange5Tiles.clear();

			if (drawActiveWeaponLos) {
				cachedActiveWeaponTiles.addAll(calculateLineOfSightTiles(playerArea, wv, activeWeaponRange, false, isAffectedByMyopia, false));
			}
			if (drawMaxRangeLos) {
				cachedMaxRangeTiles.addAll(calculateLineOfSightTiles(playerArea, wv, 10, false, false, false));
			}
			if (drawFixed1) {
				cachedFixedRange1Tiles.addAll(calculateLineOfSightTiles(playerArea, wv, fixed1Range, false, isAffectedByMyopiaRange1, false));
			}
			if (drawFixed2) {
				cachedFixedRange2Tiles.addAll(calculateLineOfSightTiles(playerArea, wv, fixed2Range, false, isAffectedByMyopiaRange2, false));
			}
			if (drawFixed3) {
				cachedFixedRange3Tiles.addAll(calculateLineOfSightTiles(playerArea, wv, fixed3Range, false, isAffectedByMyopiaRange3, false));
			}
			if (drawFixed4) {
				cachedFixedRange4Tiles.addAll(calculateLineOfSightTiles(playerArea, wv, fixed4Range, false, isAffectedByMyopiaRange4, false));
			}
			if (drawFixed5) {
				cachedFixedRange5Tiles.addAll(calculateLineOfSightTiles(playerArea, wv, fixed5Range, false, isAffectedByMyopiaRange5, false));
			}

			lastPlayerLocation = currentLocation;
			lastCalculatedActiveRange = activeWeaponRange;
			lastPvpAreaActive = pvpAreaActive;
			forceRecalculate = false;
		}

		if (!plugin.isPlayerLosToggledOff())
		{
			if (!mutuallyExcludedPlayerLos)
			{
				List<RenderLayer> layers = new ArrayList<>();

				if (drawActiveWeaponLos) layers.add(new RenderLayer(activeWeaponRange, cachedActiveWeaponTiles, activeWeaponFillColor, activeWeaponOutlineColor, activeRangeLineWidth));
				if (drawMaxRangeLos) layers.add(new RenderLayer(10, cachedMaxRangeTiles, maxRangeFillColor, maxRangeOutlineColor, maxRangeLineWidth));
				if (drawFixed1) layers.add(new RenderLayer(fixed1Range, cachedFixedRange1Tiles, fixed1FillColor, fixed1OutlineColor, fixed1LineWidth));
				if (drawFixed2) layers.add(new RenderLayer(fixed2Range, cachedFixedRange2Tiles, fixed2FillColor, fixed2OutlineColor, fixed2LineWidth));
				if (drawFixed3) layers.add(new RenderLayer(fixed3Range, cachedFixedRange3Tiles, fixed3FillColor, fixed3OutlineColor, fixed3LineWidth));
				if (drawFixed4) layers.add(new RenderLayer(fixed4Range, cachedFixedRange4Tiles, fixed4FillColor, fixed4OutlineColor, fixed4LineWidth));
				if (drawFixed5) layers.add(new RenderLayer(fixed5Range, cachedFixedRange5Tiles, fixed5FillColor, fixed5OutlineColor, fixed5LineWidth));

				// Sort rendering layers from Largest range to Smallest range
				layers.sort(null);

				for (RenderLayer layer : layers) {
					drawTilesArea(graphics, layer.tiles, layer.fill, layer.outline, layer.lineWidth);
				}
			}

			if (enabledAnyHighlight)
			{
				highlightVisibleEnemies(wv, playerArea, pvpAreaActive);
			}
		}

		return null;
	}

	/**
	 * Checks the user's cursor to see if they are hovering over a supported NPC,
	 * and draws its line of sight if they are.
	 */
	private boolean drawHoveredNpcLos(Graphics2D graphics, WorldView wv) {
		MenuEntry[] menuEntries = client.getMenu().getMenuEntries();
		if (menuEntries == null || menuEntries.length == 0) {
			lastHoveredNpc = null;
			return false;
		}

		MenuEntry topEntry = menuEntries[menuEntries.length - 1];
		NPC hoveredNpc = topEntry.getNpc();

		if (hoveredNpc == null || hoveredNpc.getWorldArea() == null) {
			lastHoveredNpc = null;
			return false;
		}

		int npcId = hoveredNpc.getId();
		String npcName = hoveredNpc.getName();

		List<NpcLosDef> defs = npcLosDefinitionsById.get(npcId);
		if (defs == null && npcName != null) {
			defs = npcLosDefinitionsByName.get(npcName.toLowerCase());
		}

		if (defs == null || defs.isEmpty()) {
			lastHoveredNpc = null;
			return false;
		}

		WorldPoint currentNpcLocation = hoveredNpc.getWorldLocation();
		if (hoveredNpc != lastHoveredNpc || !currentNpcLocation.equals(lastHoveredNpcLocation)) {
			cachedHoveredNpcTilesByStyle.clear();

			for (NpcLosDef def : defs) {
				if (def.range >= 0) {
					Set<WorldPoint> tiles = calculateLineOfSightTiles(hoveredNpc.getWorldArea(), wv, def.range, true, false, def.diagonalMelee);
					cachedHoveredNpcTilesByStyle.computeIfAbsent(def.style, k -> new HashSet<>()).addAll(tiles);
				}
			}

			lastHoveredNpc = hoveredNpc;
			lastHoveredNpcLocation = currentNpcLocation;
		}

		boolean drawn = false;
		for (Map.Entry<CombatStyle, Set<WorldPoint>> entry : cachedHoveredNpcTilesByStyle.entrySet()) {
			CombatStyle style = entry.getKey();
			Color outlineColor = getOutlineColorForStyle(style);
			Color fillColor = getFillColorForStyle(style);
			float lineWidth = getLineWidthForStyle(style);
			drawTilesArea(graphics, entry.getValue(), fillColor, outlineColor, lineWidth);
			drawn |= !entry.getValue().isEmpty();
		}
		return drawn;
	}

	/**
	 * Draws the line of sight of every NPC on the always shown list, without requiring a hover.
	 * Tiles are cached per NPC and only recalculated when that NPC moves.
	 */
	private void drawAlwaysShownNpcLos(Graphics2D graphics, WorldView wv) {
		if (alwaysShownDefinitionsByName.isEmpty() && alwaysShownDefinitionsById.isEmpty()) {
			return;
		}

		Set<NPC> seen = new HashSet<>();
		Set<WorldPoint> tiles = new HashSet<>();

		for (NPC npc : wv.npcs()) {
			if (npc == null || npc.isDead() || npc.getWorldArea() == null) continue;

			List<NpcLosDef> defs = alwaysShownDefinitionsById.get(npc.getId());
			if (defs == null && npc.getName() != null) {
				defs = alwaysShownDefinitionsByName.get(npc.getName().toLowerCase());
			}
			if (defs == null || defs.isEmpty()) continue;

			seen.add(npc);
			WorldPoint location = npc.getWorldLocation();
			CachedNpcLos cached = cachedAlwaysShownNpcLos.get(npc);

			if (cached == null || !location.equals(cached.location)) {
				Set<WorldPoint> npcTiles = new HashSet<>();
				for (NpcLosDef def : defs) {
					if (def.range >= 0) {
						npcTiles.addAll(calculateLineOfSightTiles(npc.getWorldArea(), wv, def.range, true, false, def.diagonalMelee));
					}
				}
				cached = new CachedNpcLos(location, npcTiles);
				cachedAlwaysShownNpcLos.put(npc, cached);
			}

			tiles.addAll(cached.tiles);
		}

		cachedAlwaysShownNpcLos.keySet().retainAll(seen);
		drawTilesArea(graphics, tiles, alwaysShownNpcFillColor, alwaysShownNpcOutlineColor, alwaysShownNpcLineWidth);
	}

	private void drawVirtualNpcLos(Graphics2D graphics, WorldView wv, WorldPoint cursorLocation) {
		WorldArea virtualNpcArea = new WorldArea(cursorLocation, virtualNpcSize, virtualNpcSize);

		if (!cursorLocation.equals(lastVirtualNpcLocation)) {
			cachedVirtualNpcTilesByStyle.clear();

			if (virtualNpcMeleeRange > 0) {
				cachedVirtualNpcTilesByStyle.put(CombatStyle.MELEE, calculateLineOfSightTiles(virtualNpcArea, wv, virtualNpcMeleeRange, true, false, false));
			}
			if (virtualNpcRangedRange > 0) {
				cachedVirtualNpcTilesByStyle.put(CombatStyle.RANGED, calculateLineOfSightTiles(virtualNpcArea, wv, virtualNpcRangedRange, true, false, false));
			}
			if (virtualNpcMagicRange > 0) {
				cachedVirtualNpcTilesByStyle.put(CombatStyle.MAGIC, calculateLineOfSightTiles(virtualNpcArea, wv, virtualNpcMagicRange, true, false, false));
			}
			if (virtualNpcOtherRange > 0) {
				cachedVirtualNpcTilesByStyle.put(CombatStyle.OTHER, calculateLineOfSightTiles(virtualNpcArea, wv, virtualNpcOtherRange, true, false, false));
			}

			lastVirtualNpcLocation = cursorLocation;
		}

		for (Map.Entry<CombatStyle, Set<WorldPoint>> entry : cachedVirtualNpcTilesByStyle.entrySet()) {
			CombatStyle style = entry.getKey();
			Color outlineColor = getOutlineColorForStyle(style);
			Color fillColor = getFillColorForStyle(style);
			float lineWidth = getLineWidthForStyle(style);
			drawTilesArea(graphics, entry.getValue(), fillColor, outlineColor, lineWidth);
		}

		Set<WorldPoint> footprintTiles = new HashSet<>();
		int z = cursorLocation.getPlane();
		for (int x = 0; x < virtualNpcSize; x++) {
			for (int y = 0; y < virtualNpcSize; y++) {
				footprintTiles.add(new WorldPoint(cursorLocation.getX() + x, cursorLocation.getY() + y, z));
			}
		}
		drawTilesArea(graphics, footprintTiles, virtualNpcFillColor, virtualNpcOutlineColor, virtualNpcLineWidth);
	}

	/**
	 * Return the outline color configured for the given CombatStyle
	 */
	private Color getOutlineColorForStyle(CombatStyle style) {
		switch (style) {
			case MELEE: return meleeNpcOutlineColor;
			case RANGED: return rangedNpcOutlineColor;
			case MAGIC: return magicNpcOutlineColor;
			case OTHER: return otherNpcOutlineColor;
			default: return null;
		}
	}

	/**
	 * Return the fill color configured for the given CombatStyle
	 */
	private Color getFillColorForStyle(CombatStyle style) {
		switch (style) {
			case MELEE: return meleeNpcFillColor;
			case RANGED: return rangedNpcFillColor;
			case MAGIC: return magicNpcFillColor;
			case OTHER: return otherNpcFillColor;
			default: return null;
		}
	}

	/**
	 * Return the line width configured for the given CombatStyle
	 */
	private float getLineWidthForStyle(CombatStyle style) {
		switch (style) {
			case MELEE: return meleeNpcLineWidth;
			case RANGED: return rangedNpcLineWidth;
			case MAGIC: return magicNpcLineWidth;
			case OTHER: return otherNpcLineWidth;
			default: return 1.0f;
		}
	}

	/**
	 * Scans the environment and outlines valid targets, prioritizing the shortest applicable attack range.
	 */
	private void highlightVisibleEnemies(WorldView wv, WorldArea playerArea, boolean pvpAreaActive) {
		int maxNpcRange = getMaxEnabledRange(pvpAreaActive, false);
		if (maxNpcRange > 0) {
			for (NPC npc : wv.npcs()) {
				if (npc == null || npc.isDead() || npc.getCombatLevel() == 0 || npc.getWorldArea() == null) {
					continue;
				}
				highlightEnemy(npc, wv, playerArea, maxNpcRange, pvpAreaActive, false);
			}
		}

		int maxPlayerRange = getMaxEnabledRange(pvpAreaActive, true);
		if (maxPlayerRange > 0) {
			for (Player player : wv.players()) {
				if (player == null || player.getWorldArea() == null ||
					playerArea.distanceTo(player.getWorldArea()) > maxPlayerRange || !plugin.canAttackPlayer(player)) {
					continue;
				}
				highlightEnemy(player, wv, playerArea, maxPlayerRange, pvpAreaActive, true);
			}
		}
	}

	private int getMaxEnabledRange(boolean pvpAreaActive, boolean players) {
		int maxEnabledRange = 0;
		if (isHighlightEnabled(enabledHighlightActiveWeaponNpc, activeWeaponLosMode, pvpAreaActive, players)) {
			maxEnabledRange = Math.max(maxEnabledRange, activeWeaponRange);
		}
		if (isHighlightEnabled(enabledHighlightMaxRangeNpc, maxRangeLosMode, pvpAreaActive, players)) {
			maxEnabledRange = Math.max(maxEnabledRange, 10);
		}
		if (isHighlightEnabled(enabledFixed1NpcHighlight, fixedRange1LosMode, pvpAreaActive, players)) {
			maxEnabledRange = Math.max(maxEnabledRange, fixed1Range);
		}
		if (isHighlightEnabled(enabledFixed2NpcHighlight, fixedRange2LosMode, pvpAreaActive, players)) {
			maxEnabledRange = Math.max(maxEnabledRange, fixed2Range);
		}
		if (isHighlightEnabled(enabledFixed3NpcHighlight, fixedRange3LosMode, pvpAreaActive, players)) {
			maxEnabledRange = Math.max(maxEnabledRange, fixed3Range);
		}
		if (isHighlightEnabled(enabledFixed4NpcHighlight, fixedRange4LosMode, pvpAreaActive, players)) {
			maxEnabledRange = Math.max(maxEnabledRange, fixed4Range);
		}
		if (isHighlightEnabled(enabledFixed5NpcHighlight, fixedRange5LosMode, pvpAreaActive, players)) {
			maxEnabledRange = Math.max(maxEnabledRange, fixed5Range);
		}
		return maxEnabledRange;
	}

	private boolean isHighlightEnabled(boolean configured, PlayerLosMode mode, boolean pvpAreaActive, boolean players) {
		return configured && (players ? pvpAreaActive && mode.supportsPvp() : mode.isActive(pvpAreaActive));
	}

	private void highlightEnemy(Actor actor, WorldView wv, WorldArea playerArea, int maxEnabledRange, boolean pvpAreaActive, boolean players) {
		WorldArea targetArea = actor.getWorldArea();
		int distance = playerArea.distanceTo(targetArea);
		if (distance > maxEnabledRange) {
			return;
		}

		boolean inActiveRange = (activeWeaponRange == 1) ? playerArea.isInMeleeDistance(targetArea) : (distance <= activeWeaponRange);
		boolean inFixed1Range = (fixed1Range == 1) ? playerArea.isInMeleeDistance(targetArea) : (distance <= fixed1Range);
		boolean inFixed2Range = (fixed2Range == 1) ? playerArea.isInMeleeDistance(targetArea) : (distance <= fixed2Range);
		boolean inFixed3Range = (fixed3Range == 1) ? playerArea.isInMeleeDistance(targetArea) : (distance <= fixed3Range);
		boolean inFixed4Range = (fixed4Range == 1) ? playerArea.isInMeleeDistance(targetArea) : (distance <= fixed4Range);
		boolean inFixed5Range = (fixed5Range == 1) ? playerArea.isInMeleeDistance(targetArea) : (distance <= fixed5Range);

		Color enemyHighlightColor = null;
		float strokeWidth = 0f;
		int bestRange = Integer.MAX_VALUE;

		if (isHighlightEnabled(enabledHighlightMaxRangeNpc, maxRangeLosMode, pvpAreaActive, players) && distance <= 10) {
			enemyHighlightColor = maxRangeOutlineColor;
			strokeWidth = maxRangeLineWidth;
			bestRange = 10;
		}

		if (isHighlightEnabled(enabledHighlightActiveWeaponNpc, activeWeaponLosMode, pvpAreaActive, players) && inActiveRange && activeWeaponRange < bestRange) {
			enemyHighlightColor = activeWeaponOutlineColor;
			strokeWidth = activeRangeLineWidth;
			bestRange = activeWeaponRange;
		}

		if (isHighlightEnabled(enabledFixed1NpcHighlight, fixedRange1LosMode, pvpAreaActive, players) && inFixed1Range && fixed1Range < bestRange) {
			enemyHighlightColor = fixed1OutlineColor;
			strokeWidth = fixed1LineWidth;
			bestRange = fixed1Range;
		}

		if (isHighlightEnabled(enabledFixed2NpcHighlight, fixedRange2LosMode, pvpAreaActive, players) && inFixed2Range && fixed2Range < bestRange) {
			enemyHighlightColor = fixed2OutlineColor;
			strokeWidth = fixed2LineWidth;
			bestRange = fixed2Range;
		}

		if (isHighlightEnabled(enabledFixed3NpcHighlight, fixedRange3LosMode, pvpAreaActive, players) && inFixed3Range && fixed3Range < bestRange) {
			enemyHighlightColor = fixed3OutlineColor;
			strokeWidth = fixed3LineWidth;
			bestRange = fixed3Range;
		}

		if (isHighlightEnabled(enabledFixed4NpcHighlight, fixedRange4LosMode, pvpAreaActive, players) && inFixed4Range && fixed4Range < bestRange) {
			enemyHighlightColor = fixed4OutlineColor;
			strokeWidth = fixed4LineWidth;
			bestRange = fixed4Range;
		}

		if (isHighlightEnabled(enabledFixed5NpcHighlight, fixedRange5LosMode, pvpAreaActive, players) && inFixed5Range && fixed5Range < bestRange) {
			enemyHighlightColor = fixed5OutlineColor;
			strokeWidth = fixed5LineWidth;
		}

		if (enemyHighlightColor != null && playerArea.hasLineOfSightTo(wv, targetArea)) {
			modelOutlineRenderer.drawOutline(actor, Math.max(1, Math.round(strokeWidth)), enemyHighlightColor, 0);
		}
	}

	/**
	 * Renders a set of WorldPoints to the screen efficiently using edge-detection.
	 * Bypasses the highly unoptimized java.awt.geom.Area CSG calculations.
	 */
	private void drawTilesArea(Graphics2D graphics, Set<WorldPoint> tiles, Color fill, Color outline, float strokeWidth) {
		if (tiles.isEmpty()) return;

		for (WorldPoint wp : tiles) {
			LocalPoint lp = LocalPoint.fromWorld(client, wp);
			if (lp == null) continue;

			Polygon poly = Perspective.getCanvasTilePoly(client, lp);
			if (poly == null) continue;

			if (fill != null) {
				graphics.setColor(fill);
				graphics.fill(poly);
			}

			if (outline != null) {
				graphics.setColor(outline);
				graphics.setStroke(new BasicStroke(strokeWidth));

				if (!tiles.contains(wp.dy(-1))) {
					graphics.drawLine(poly.xpoints[0], poly.ypoints[0], poly.xpoints[1], poly.ypoints[1]);
				}

				if (!tiles.contains(wp.dx(1))) {
					graphics.drawLine(poly.xpoints[1], poly.ypoints[1], poly.xpoints[2], poly.ypoints[2]);
				}

				if (!tiles.contains(wp.dy(1))) {
					graphics.drawLine(poly.xpoints[2], poly.ypoints[2], poly.xpoints[3], poly.ypoints[3]);
				}

				if (!tiles.contains(wp.dx(-1))) {
					graphics.drawLine(poly.xpoints[3], poly.ypoints[3], poly.xpoints[0], poly.ypoints[0]);
				}
			}
		}
	}

	/**
	 * Calculates the line of sight area dynamically based on the size of the source entity
	 * and returns the valid tiles.
	 */
	private Set<WorldPoint> calculateLineOfSightTiles(WorldArea sourceArea, WorldView wv, int range, boolean isNpc, boolean isAffectedByMyopia, boolean diagonalMelee) {
		range = clampOptionalRange(range);
		Set<WorldPoint> tiles = new HashSet<>();
		int z = sourceArea.getPlane();

		int minX = sourceArea.getX() - range;
		int maxX = sourceArea.getX() + sourceArea.getWidth() - 1 + range;
		int minY = sourceArea.getY() - range;
		int maxY = sourceArea.getY() + sourceArea.getHeight() - 1 + range;

		CollisionData[] collisionData = wv.getCollisionMaps();
		int[][] collisionFlags = (collisionData != null && collisionData[z] != null) ? collisionData[z].getFlags() : null;

		for (int x = minX; x <= maxX; x++) {
			for (int y = minY; y <= maxY; y++) {
				if (collisionFlags != null) {
					int sceneX = x - wv.getBaseX();
					int sceneY = y - wv.getBaseY();

					if (sceneX >= 0 && sceneX < 104 && sceneY >= 0 && sceneY < 104) {
						int flag = collisionFlags[sceneX][sceneY];
						if ((flag & (CollisionDataFlag.BLOCK_MOVEMENT_OBJECT | CollisionDataFlag.BLOCK_MOVEMENT_FLOOR)) != 0) {
							continue;
						}
					}
				}

				WorldPoint targetPoint = new WorldPoint(x, y, z);
				WorldArea targetTile = new WorldArea(targetPoint, 1, 1);

				boolean inRange;
				if (range == 1 && !isAffectedByMyopia && !diagonalMelee) {
					inRange = sourceArea.isInMeleeDistance(targetTile);
				} else {
					inRange = sourceArea.distanceTo(targetTile) <= range;
				}

				if (inRange) {
					boolean hasLos;

					if (isNpc) {
						int nearestX = Math.max(sourceArea.getX(), Math.min(targetPoint.getX(), sourceArea.getX() + sourceArea.getWidth() - 1));
						int nearestY = Math.max(sourceArea.getY(), Math.min(targetPoint.getY(), sourceArea.getY() + sourceArea.getHeight() - 1));
						WorldArea nearestSourceTile = new WorldArea(nearestX, nearestY, 1, 1, z);

						hasLos = targetTile.hasLineOfSightTo(wv, nearestSourceTile);
					} else {
						hasLos = sourceArea.hasLineOfSightTo(wv, targetTile);
					}

					if (hasLos) {
						tiles.add(targetPoint);
					}
				}
			}
		}
		return tiles;
	}
}
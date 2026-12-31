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

import static com.dynamiclos.PluginConstants.DEFAULT_MAGIC_NPC_DEFS;
import static com.dynamiclos.PluginConstants.DEFAULT_MELEE_NPC_DEFS;
import static com.dynamiclos.PluginConstants.DEFAULT_OTHER_NPC_DEFS;
import static com.dynamiclos.PluginConstants.DEFAULT_RANGED_NPC_DEFS;
import static com.dynamiclos.PluginConstants.MAX_CONFIGURABLE_RANGE;
import static com.dynamiclos.PluginConstants.PLUGIN_CONFIG_GROUP;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import java.awt.Color;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import javax.inject.Inject;
import net.runelite.client.config.ConfigItemDescriptor;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.config.Keybind;
import net.runelite.client.config.Range;

final class DynamicLineOfSightConfigTransfer
{
	private static final String FORMAT = "dynamic-line-of-sight";
	private static final int VERSION = 1;
	private static final Set<String> NPC_DEFINITION_KEYS = new HashSet<>(Arrays.asList(
		"meleeNpcDefs",
		"rangedNpcDefs",
		"magicNpcDefs",
		"otherNpcDefs",
		"alwaysShownNpcDefs"
	));
	private static final Set<String> PVP_ACTIVATION_KEYS = Set.of(
		"activeInOpenWorldPvp",
		"activeInPvpMinigames"
	);

	private final DynamicLineOfSightConfig config;
	private final ConfigManager configManager;

	private final Gson gson;
	private final Map<String, ConfigItemDescriptor> itemDescriptors = new HashMap<>();
	private final List<Section> sections;

	@Inject
	DynamicLineOfSightConfigTransfer(
		DynamicLineOfSightConfig config,
		ConfigManager configManager,
		Gson gson)
	{
		this.config = config;
		this.configManager = configManager;
		this.gson = gson;

		for (ConfigItemDescriptor descriptor : configManager.getConfigDescriptor(config).getItems())
		{
			itemDescriptors.put(descriptor.getItem().keyName(), descriptor);
		}

		sections = List.of(new Section("pvpActivation", "PvP activation", Arrays.asList(
			"activeInOpenWorldPvp",
			"activeInPvpMinigames"
		)), new Section("npcLos", "NPC line of sight", Arrays.asList(
			"enableNpcLos",
			"enableNpcLosMenu",
			"broadcastGameMessageNpcLos",
			"npcLosHotkey",
			"meleeNpcOutlineColor",
			"meleeNpcFillColor",
			"meleeNpcLineWidth",
			"meleeNpcDefs",
			"rangedNpcOutlineColor",
			"rangedNpcFillColor",
			"rangedNpcLineWidth",
			"rangedNpcDefs",
			"magicNpcOutlineColor",
			"magicNpcFillColor",
			"magicNpcLineWidth",
			"magicNpcDefs",
			"otherNpcOutlineColor",
			"otherNpcFillColor",
			"otherNpcLineWidth",
			"otherNpcDefs"
		)), new Section("virtualNpc", "Virtual NPC line of sight", Arrays.asList(
			"virtualNpcLosHotkey",
			"virtualNpcSize",
			"virtualNpcMeleeRange",
			"virtualNpcRangedRange",
			"virtualNpcMagicRange",
			"virtualNpcOtherRange",
			"virtualNpcOutlineColor",
			"virtualNpcFillColor",
			"virtualNpcLineWidth"
		)), new Section("alwaysShownNpc", "Always shown NPC line of sight", Arrays.asList(
			"enableAlwaysShownNpcLos",
			"alwaysShownNpcDefs",
			"alwaysShownNpcOutlineColor",
			"alwaysShownNpcFillColor",
			"alwaysShownNpcLineWidth"
		)), fixedRangeSection(1), fixedRangeSection(2), fixedRangeSection(3), fixedRangeSection(4), fixedRangeSection(5));
	}

	private static Section fixedRangeSection(int number)
	{
		return new Section("fixedRange" + number, "Fixed Range " + number, Arrays.asList(
			"drawFixedRange" + number,
			"highlightEnemiesWithinFixedRange" + number,
			"fixedRange" + number + "LosMode",
			"fixedRange" + number + "Distance",
			"fixedRange" + number + "OutlineColor",
			"fixedRange" + number + "FillColor",
			"fixedRange" + number + "LineWidth"
		));
	}

	List<Section> getSections()
	{
		return sections;
	}

	boolean isSelectedByDefault(Section section)
	{
		switch (section.id)
		{
			case "npcLos":
				return config.enableNpcLos();
			case "virtualNpc":
				return !Keybind.NOT_SET.equals(config.virtualNpcLosHotkey());
			case "alwaysShownNpc":
				return config.enableAlwaysShownNpcLos();
			case "fixedRange1":
				return config.drawFixedRange1();
			case "fixedRange2":
				return config.drawFixedRange2();
			case "fixedRange3":
				return config.drawFixedRange3();
			case "fixedRange4":
				return config.drawFixedRange4();
			case "fixedRange5":
				return config.drawFixedRange5();
			default:
				return false;
		}
	}

	String export(Set<String> selectedSectionIds, boolean excludeStyling)
	{
		JsonObject root = new JsonObject();
		root.addProperty("format", FORMAT);
		root.addProperty("version", VERSION);
		JsonObject exportedSections = new JsonObject();
		root.add("sections", exportedSections);

		for (Section section : sections)
		{
			if (!selectedSectionIds.contains(section.id))
			{
				continue;
			}

			JsonObject values = new JsonObject();
			for (String key : section.keys)
			{
				if (isControlKey(key) || excludeStyling && isStylingKey(key))
				{
					continue;
				}

				String value = configManager.getConfiguration(PLUGIN_CONFIG_GROUP, key);
				if (NPC_DEFINITION_KEYS.contains(key))
				{
					if (value == null)
					{
						value = getDefaultNpcDefinitions(key);
					}
					value = getNonDefaultNpcDefinitions(key, value);
					if (value.isEmpty())
					{
						continue;
					}
				}
				else if (value == null)
				{
					throw new IllegalArgumentException("Unable to read configuration value: " + key);
				}

				if (!isValidValue(key, value))
				{
					throw new IllegalArgumentException("Configuration value is invalid: " + key);
				}
				values.addProperty(key, value);
			}

			if (values.size() > 0)
			{
				exportedSections.add(section.id, values);
			}
		}

		return gson.toJson(root);
	}

	private String getNonDefaultNpcDefinitions(String key, String value)
	{
		Set<String> defaultEntries = new HashSet<>();
		for (NpcDefinition definition : parseNpcDefinitions(getDefaultNpcDefinitions(key)))
		{
			defaultEntries.add(definition.canonicalEntry);
		}

		List<String> customEntries = new ArrayList<>();
		for (NpcDefinition definition : parseNpcDefinitions(value))
		{
			if (!defaultEntries.contains(definition.canonicalEntry))
			{
				customEntries.add(definition.entry);
			}
		}
		return String.join("\n", customEntries);
	}

	private static String getDefaultNpcDefinitions(String key)
	{
		switch (key)
		{
			case "meleeNpcDefs":
				return DEFAULT_MELEE_NPC_DEFS;
			case "rangedNpcDefs":
				return DEFAULT_RANGED_NPC_DEFS;
			case "magicNpcDefs":
				return DEFAULT_MAGIC_NPC_DEFS;
			case "otherNpcDefs":
				return DEFAULT_OTHER_NPC_DEFS;
			case "alwaysShownNpcDefs":
				return "";
			default:
				throw new IllegalArgumentException("Unknown NPC definition key: " + key);
		}
	}

	ImportData parseImport(String json)
	{
		if (json == null || json.trim().isEmpty())
		{
			throw new IllegalArgumentException("The clipboard is empty");
		}

		json = unwrapMarkdown(json);

		JsonElement rootElement;
		try
		{
			rootElement = new JsonParser().parse(json);
		}
		catch (RuntimeException ex)
		{
			throw new IllegalArgumentException("The clipboard does not contain valid JSON", ex);
		}

		if (!rootElement.isJsonObject())
		{
			throw new IllegalArgumentException("The clipboard does not contain a Dynamic line of sight export");
		}

		JsonObject root = rootElement.getAsJsonObject();
		if (!isStringProperty(root, "format", FORMAT) || !isStringProperty(root, "version", String.valueOf(VERSION)))
		{
			throw new IllegalArgumentException("The clipboard data has an unsupported format or version");
		}

		JsonElement sectionsElement = root.get("sections");
		if (sectionsElement == null || !sectionsElement.isJsonObject())
		{
			throw new IllegalArgumentException("The clipboard data does not contain configuration sections");
		}

		JsonObject copiedSections = sectionsElement.getAsJsonObject();
		Map<String, Map<String, String>> validSections = new LinkedHashMap<>();
		List<String> skippedSections = new ArrayList<>();
		Set<String> knownSectionIds = new HashSet<>();

		for (Section section : sections)
		{
			knownSectionIds.add(section.id);
			JsonElement sectionElement = copiedSections.get(section.id);
			if (sectionElement == null)
			{
				continue;
			}

			try
			{
				validSections.put(section.id, validateSection(section, sectionElement));
			}
			catch (IllegalArgumentException ex)
			{
				skippedSections.add(section.name + " (" + ex.getMessage() + ")");
			}
		}

		for (Map.Entry<String, JsonElement> copiedSection : copiedSections.entrySet())
		{
			String copiedSectionId = copiedSection.getKey();
			if (!knownSectionIds.contains(copiedSectionId))
			{
				skippedSections.add("Unknown section: " + copiedSectionId);
			}
		}

		return new ImportData(validSections, skippedSections);
	}

	private static String unwrapMarkdown(String json)
	{
		String trimmed = json.trim();
		if (!trimmed.startsWith("```") || !trimmed.endsWith("```"))
		{
			return json;
		}

		int openingEnd = trimmed.indexOf('\n');
		if (openingEnd < 0 || openingEnd >= trimmed.length() - 3)
		{
			return json;
		}
		return trimmed.substring(openingEnd + 1, trimmed.length() - 3).trim();
	}

	private static boolean isStringProperty(JsonObject object, String name, String expected)
	{
		JsonElement element = object.get(name);
		if (element == null || !element.isJsonPrimitive())
		{
			return false;
		}

		JsonPrimitive primitive = element.getAsJsonPrimitive();
		return (primitive.isString() || primitive.isNumber()) && expected.equals(primitive.getAsString());
	}

	private Map<String, String> validateSection(Section section, JsonElement element)
	{
		if (!element.isJsonObject())
		{
			throw new IllegalArgumentException("section is not an object");
		}

		Map<String, String> values = new LinkedHashMap<>();
		JsonObject object = element.getAsJsonObject();
		for (Map.Entry<String, JsonElement> entry : object.entrySet())
		{
			String key = entry.getKey();
			JsonElement value = entry.getValue();
			if (!section.keys.contains(key))
			{
				throw new IllegalArgumentException("unknown setting " + key);
			}
			if (isControlKey(key))
			{
				continue;
			}
			if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString())
			{
				throw new IllegalArgumentException("invalid value for " + key);
			}

			String stringValue = value.getAsString();
			if (!isValidValue(key, stringValue))
			{
				throw new IllegalArgumentException("invalid value for " + key);
			}
			values.put(key, stringValue);
		}

		if (values.isEmpty())
		{
			throw new IllegalArgumentException("section is empty");
		}
		return values;
	}

	private boolean isValidValue(String key, String value)
	{
		ConfigItemDescriptor descriptor = itemDescriptors.get(key);
		if (descriptor == null || value == null)
		{
			return false;
		}

		try
		{
			if (NPC_DEFINITION_KEYS.contains(key))
			{
				parseNpcDefinitions(value);
				return true;
			}

			Class<?> type = descriptor.getType() instanceof Class ? (Class<?>) descriptor.getType() : null;
			if (type == boolean.class)
			{
				return "true".equalsIgnoreCase(value) || "false".equalsIgnoreCase(value);
			}
			if (type == int.class)
			{
				int intValue = Integer.parseInt(value);
				Range range = descriptor.getRange();
				return (range == null || intValue >= range.min()) && (range == null || intValue <= range.max());
			}
			if (type == double.class)
			{
				double doubleValue = Double.parseDouble(value);
				return Double.isFinite(doubleValue) && doubleValue >= 0;
			}
			if (type == Color.class)
			{
				Integer.parseInt(value);
				return true;
			}
			if (type != null && type.isEnum())
			{
				for (Object constant : type.getEnumConstants())
				{
					if (((Enum<?>) constant).name().equals(value))
					{
						return true;
					}
				}
				return false;
			}
			if (type == Keybind.class)
			{
				String[] parts = value.split(":", -1);
				return parts.length == 2 && Integer.parseInt(parts[0]) >= 0 && Integer.parseInt(parts[1]) >= 0;
			}
		}
		catch (RuntimeException ex)
		{
			return false;
		}
		return false;
	}

	int importConfigurations(ImportData data, Set<String> selectedSectionIds, boolean ignoreStyling)
	{
		int importedValues = 0;
		for (Section section : sections)
		{
			if (!selectedSectionIds.contains(section.id))
			{
				continue;
			}

			Map<String, String> copiedValues = data.values.get(section.id);
			if (copiedValues == null)
			{
				continue;
			}

			for (String key : section.keys)
			{
				String value = copiedValues.get(key);
				if (isControlKey(key) || value == null || ignoreStyling && isStylingKey(key))
				{
					continue;
				}

				if (NPC_DEFINITION_KEYS.contains(key))
				{
					String currentValue = configManager.getConfiguration(PLUGIN_CONFIG_GROUP, key);
					if (currentValue == null)
					{
						currentValue = getDefaultNpcDefinitions(key);
					}
					value = mergeNpcDefinitions(currentValue, value);
				}
				configManager.setConfiguration(PLUGIN_CONFIG_GROUP, key, value);
				importedValues++;
			}
		}
		return importedValues;
	}

	String mergeNpcDefinitions(String currentValue, String importedValue)
	{
		List<NpcDefinition> importedDefinitions = parseNpcDefinitions(importedValue);
		List<String> mergedEntries = new ArrayList<>();
		for (String entry : splitNpcEntries(currentValue))
		{
			mergedEntries.add(entry.trim());
		}

		for (NpcDefinition importedDefinition : importedDefinitions)
		{
			mergedEntries.removeIf(existingEntry ->
			{
				try
				{
					List<NpcDefinition> existingDefinitions = parseNpcDefinitions(existingEntry);
					return existingDefinitions.size() == 1
						&& existingDefinitions.get(0).identityKey.equals(importedDefinition.identityKey);
				}
				catch (IllegalArgumentException ex)
				{
					return false;
				}
			});
			mergedEntries.add(importedDefinition.entry);
		}

		return String.join("\n", mergedEntries);
	}

	private boolean isControlKey(String key)
	{
		if (PVP_ACTIVATION_KEYS.contains(key))
		{
			return false;
		}

		ConfigItemDescriptor descriptor = itemDescriptors.get(key);
		if (descriptor == null)
		{
			return false;
		}

		Class<?> type = descriptor.getType() instanceof Class ? (Class<?>) descriptor.getType() : null;
		return type == boolean.class || type != null && Keybind.class.isAssignableFrom(type);
	}

	private static boolean isStylingKey(String key)
	{
		return key.endsWith("OutlineColor") || key.endsWith("FillColor") || key.endsWith("LineWidth");
	}

	private static List<NpcDefinition> parseNpcDefinitions(String value)
	{
		if (value == null)
		{
			return Collections.emptyList();
		}

		List<NpcDefinition> definitions = new ArrayList<>();
		for (String entry : splitNpcEntries(value))
		{
			String line = entry.trim();
			int separator = line.indexOf('|');
			if (separator <= 0 || separator != line.lastIndexOf('|') || separator == line.length() - 1)
			{
				throw new IllegalArgumentException("Invalid NPC definition: " + line);
			}

			String identifier = line.substring(0, separator).trim();
			String rangeValue = line.substring(separator + 1).trim();
			boolean diagonal = rangeValue.endsWith("*");
			if (diagonal)
			{
				rangeValue = rangeValue.substring(0, rangeValue.length() - 1).trim();
			}

			final int range;
			try
			{
				range = Integer.parseInt(rangeValue);
			}
			catch (NumberFormatException ex)
			{
				throw new IllegalArgumentException("Invalid NPC range: " + line, ex);
			}
			if (identifier.isEmpty() || range < 0)
			{
				throw new IllegalArgumentException("Invalid NPC definition: " + line);
			}
			if (range > MAX_CONFIGURABLE_RANGE)
			{
				throw new IllegalArgumentException("NPC range exceeds maximum of " + MAX_CONFIGURABLE_RANGE + ": " + line);
			}

			boolean numericIdentifier = identifier.chars().allMatch(Character::isDigit);
			String identityKey;
			String normalizedIdentifier;
			if (numericIdentifier)
			{
				try
				{
					int id = Integer.parseInt(identifier);
					identityKey = "id:" + id;
					normalizedIdentifier = String.valueOf(id);
				}
				catch (NumberFormatException ex)
				{
					throw new IllegalArgumentException("Invalid NPC ID: " + line, ex);
				}
			}
			else
			{
				identityKey = "name:" + identifier.toLowerCase(Locale.ROOT);
				normalizedIdentifier = identifier;
			}

			String normalizedRange = range + (diagonal ? "*" : "");
			definitions.add(new NpcDefinition(
				identityKey,
				identityKey + "|" + normalizedRange,
				normalizedIdentifier + "|" + normalizedRange
			));
		}
		return definitions;
	}

	private static List<String> splitNpcEntries(String value)
	{
		if (value == null || value.trim().isEmpty())
		{
			return Collections.emptyList();
		}
		String normalized = value.replace("\r\n", "\n").replace('\r', '\n').replace(',', '\n');
		List<String> entries = new ArrayList<>();
		for (String entry : normalized.split("\n", -1))
		{
			if (!entry.trim().isEmpty())
			{
				entries.add(entry);
			}
		}
		return entries;
	}

	static final class Section
	{
		private final String id;
		private final String name;
		private final List<String> keys;

		private Section(String id, String name, List<String> keys)
		{
			this.id = id;
			this.name = name;
			this.keys = keys;
		}

		String getId()
		{
			return id;
		}

		String getName()
		{
			return name;
		}
	}

	static final class ImportData
	{
		private final Map<String, Map<String, String>> values;
		private final List<String> skippedSections;

		private ImportData(Map<String, Map<String, String>> values, List<String> skippedSections)
		{
			this.values = values;
			this.skippedSections = skippedSections;
		}

		boolean contains(Section section)
		{
			return values.containsKey(section.id);
		}

		List<String> getSkippedSections()
		{
			return skippedSections;
		}
	}

	private static final class NpcDefinition
	{
		private final String identityKey;
		private final String canonicalEntry;
		private final String entry;

		private NpcDefinition(String identityKey, String canonicalEntry, String entry)
		{
			this.identityKey = identityKey;
			this.canonicalEntry = canonicalEntry;
			this.entry = entry;
		}
	}
}

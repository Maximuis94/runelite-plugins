/*
 * Copyright (c) 2026, maximuis94 <https://github.com/maximuis94>
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are met:
 *
 * 1. Redistributions of source code must retain the above copyright notice,
 *    this list of conditions and the following disclaimer.
 * 2. Redistributions in binary form must reproduce the above copyright
 *    notice, this list of conditions and the following disclaimer in the
 *    documentation and/or other materials provided with the distribution.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
 * AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
 * IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE
 * ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDER OR CONTRIBUTORS BE
 * LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR
 * CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF
 * SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS
 * INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN
 * CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE)
 * ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF ADVISED OF THE
 * POSSIBILITY OF SUCH DAMAGE.
 */
package com.dynamiclos;

import static com.dynamiclos.PluginConstants.PLUGIN_CONFIG_GROUP;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Toolkit;
import java.awt.datatransfer.Clipboard;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.StringSelection;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import javax.inject.Inject;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTextArea;
import javax.swing.ScrollPaneConstants;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingUtilities;
import javax.swing.border.CompoundBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.border.MatteBorder;
import net.runelite.client.config.ConfigDescriptor;
import net.runelite.client.config.ConfigItemDescriptor;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.config.ConfigObject;
import net.runelite.client.config.ConfigSectionDescriptor;
import net.runelite.client.config.Keybind;
import net.runelite.client.config.ModifierlessKeybind;
import net.runelite.client.config.Range;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.DynamicGridLayout;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.PluginPanel;
import net.runelite.client.ui.components.ColorJButton;
import net.runelite.client.ui.components.colorpicker.ColorPickerManager;
import net.runelite.client.ui.components.colorpicker.RuneliteColorPicker;
import net.runelite.client.util.ColorUtil;
import net.runelite.client.util.ImageUtil;
import net.runelite.client.util.SwingUtil;

public class DynamicLineOfSightConfigPanel extends PluginPanel
{
	private static final int SPINNER_FIELD_WIDTH = 6;
	private static final ImageIcon SECTION_EXPAND_ICON;
	private static final ImageIcon SECTION_RETRACT_ICON;

	static
	{
		BufferedImage sectionRetractIcon = ImageUtil.loadImageResource(DynamicLineOfSightConfigPanel.class, "/util/arrow_right.png");
		sectionRetractIcon = ImageUtil.luminanceOffset(sectionRetractIcon, -121);
		SECTION_EXPAND_ICON = new ImageIcon(sectionRetractIcon);
		SECTION_RETRACT_ICON = new ImageIcon(ImageUtil.rotateImage(sectionRetractIcon, Math.PI / 2));
	}

	private final DynamicLineOfSightConfig config;
	private final ConfigManager configManager;
	private final ColorPickerManager colorPickerManager;
	private final DynamicLineOfSightConfigTransfer configTransfer;
	private final ConfigDescriptor configDescriptor;
	private final Map<ConfigSectionDescriptor, Boolean> sectionExpandStates = new HashMap<>();
	private final JPanel mainPanel;

	@Inject
	DynamicLineOfSightConfigPanel(
		DynamicLineOfSightConfig config,
		ConfigManager configManager,
		ColorPickerManager colorPickerManager,
		DynamicLineOfSightConfigTransfer configTransfer)
	{
		super(false);
		this.config = config;
		this.configManager = configManager;
		this.colorPickerManager = colorPickerManager;
		this.configTransfer = configTransfer;
		this.configDescriptor = configManager.getConfigDescriptor(config);
		configManager.setDefaultConfiguration(config, false);

		setLayout(new BorderLayout());
		setBackground(ColorScheme.DARK_GRAY_COLOR);

		JPanel topPanel = new JPanel();
		topPanel.setBorder(new EmptyBorder(10, 10, 10, 10));
		topPanel.setLayout(new BorderLayout(0, BORDER_OFFSET));
		add(topPanel, BorderLayout.NORTH);

		JLabel title = new JLabel("Dynamic line of sight");
		title.setForeground(Color.WHITE);
		topPanel.add(title);

		mainPanel = new FixedWidthPanel();
		mainPanel.setBorder(new EmptyBorder(8, 10, 10, 10));
		mainPanel.setLayout(new DynamicGridLayout(0, 1, 0, 5));
		mainPanel.setAlignmentX(Component.LEFT_ALIGNMENT);

		JPanel northPanel = new FixedWidthPanel();
		northPanel.setLayout(new BorderLayout());
		northPanel.add(mainPanel, BorderLayout.NORTH);

		JScrollPane scrollPane = new JScrollPane(northPanel);
		scrollPane.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
		add(scrollPane, BorderLayout.CENTER);
	}

	@Override
	public void onActivate()
	{
		super.onActivate();
		rebuild();
	}

	@Override
	public Dimension getPreferredSize()
	{
		return new Dimension(PANEL_WIDTH + SCROLLBAR_WIDTH, super.getPreferredSize().height);
	}

	private void rebuild()
	{
		mainPanel.removeAll();

		Map<String, JPanel> sectionWidgets = new HashMap<>();
		Map<ConfigObject, JPanel> topLevelPanels = new TreeMap<>(
			Comparator.comparingInt(ConfigObject::position).thenComparing(ConfigObject::name));

		for (ConfigSectionDescriptor sectionDescriptor : configDescriptor.getSections())
		{
			createSection(sectionDescriptor, sectionWidgets, topLevelPanels);
		}

		for (ConfigItemDescriptor itemDescriptor : configDescriptor.getItems())
		{
			if (itemDescriptor.getItem().hidden())
			{
				continue;
			}

			JPanel item = createItem(itemDescriptor);
			JPanel section = sectionWidgets.get(itemDescriptor.getItem().section());
			if (section == null)
			{
				topLevelPanels.put(itemDescriptor, item);
			}
			else
			{
				section.add(item);
			}
		}

		topLevelPanels.values().forEach(mainPanel::add);
		mainPanel.add(createResetButton());
		revalidate();
		repaint();
	}

	private void createSection(
		ConfigSectionDescriptor sectionDescriptor,
		Map<String, JPanel> sectionWidgets,
		Map<ConfigObject, JPanel> topLevelPanels)
	{
		boolean isOpen = sectionExpandStates.getOrDefault(sectionDescriptor, !sectionDescriptor.getSection().closedByDefault());

		JPanel section = new JPanel();
		section.setLayout(new BoxLayout(section, BoxLayout.Y_AXIS));
		section.setMinimumSize(new Dimension(PANEL_WIDTH, 0));

		JPanel sectionHeader = new JPanel();
		sectionHeader.setLayout(new BorderLayout());
		sectionHeader.setMinimumSize(new Dimension(PANEL_WIDTH, 0));
		sectionHeader.setBorder(new CompoundBorder(
			new MatteBorder(0, 0, 1, 0, ColorScheme.MEDIUM_GRAY_COLOR),
			new EmptyBorder(0, 0, 3, 1)));
		section.add(sectionHeader, BorderLayout.NORTH);

		JButton sectionToggle = new JButton(isOpen ? SECTION_RETRACT_ICON : SECTION_EXPAND_ICON);
		sectionToggle.setPreferredSize(new Dimension(18, 0));
		sectionToggle.setBorder(new EmptyBorder(0, 0, 0, 5));
		sectionToggle.setToolTipText(isOpen ? "Retract" : "Expand");
		SwingUtil.removeButtonDecorations(sectionToggle);
		sectionHeader.add(sectionToggle, BorderLayout.WEST);

		String name = sectionDescriptor.getSection().name();
		JLabel sectionName = new JLabel(name);
		sectionName.setForeground(ColorScheme.BRAND_ORANGE);
		sectionName.setFont(FontManager.getRunescapeBoldFont());
		sectionName.setToolTipText("<html>" + name + ":<br>" + sectionDescriptor.getSection().description() + "</html>");
		sectionHeader.add(sectionName, BorderLayout.CENTER);

		JPanel sectionContents = new JPanel();
		sectionContents.setLayout(new DynamicGridLayout(0, 1, 0, 5));
		sectionContents.setMinimumSize(new Dimension(PANEL_WIDTH, 0));
		sectionContents.setBorder(new CompoundBorder(
			new MatteBorder(0, 0, 1, 0, ColorScheme.MEDIUM_GRAY_COLOR),
			new EmptyBorder(BORDER_OFFSET, 0, BORDER_OFFSET, 0)));
		sectionContents.setVisible(isOpen);
		section.add(sectionContents, BorderLayout.SOUTH);

		MouseAdapter adapter = new MouseAdapter()
		{
			@Override
			public void mouseClicked(MouseEvent event)
			{
				toggleSection(sectionDescriptor, sectionToggle, sectionContents);
			}
		};
		sectionToggle.addActionListener(event -> toggleSection(sectionDescriptor, sectionToggle, sectionContents));
		sectionName.addMouseListener(adapter);
		sectionHeader.addMouseListener(adapter);

		sectionWidgets.put(sectionDescriptor.getKey(), sectionContents);
		topLevelPanels.put(sectionDescriptor, section);
	}

	private void toggleSection(ConfigSectionDescriptor sectionDescriptor, JButton button, JPanel contents)
	{
		boolean newState = !contents.isVisible();
		contents.setVisible(newState);
		button.setIcon(newState ? SECTION_RETRACT_ICON : SECTION_EXPAND_ICON);
		button.setToolTipText(newState ? "Retract" : "Expand");
		sectionExpandStates.put(sectionDescriptor, newState);
		SwingUtilities.invokeLater(contents::revalidate);
	}

	private JPanel createItem(ConfigItemDescriptor itemDescriptor)
	{
		if ("importExportSidebarNotice".equals(itemDescriptor.getItem().keyName()))
		{
			return createTransferButtons();
		}

		JPanel item = new JPanel();
		item.setLayout(new BorderLayout());
		item.setMinimumSize(new Dimension(PANEL_WIDTH, 0));

		String name = itemDescriptor.getItem().name();
		JLabel configEntryName = new JLabel(name);
		configEntryName.setForeground(Color.WHITE);
		String description = itemDescriptor.getItem().description();
		if (!description.isEmpty())
		{
			configEntryName.setToolTipText("<html>" + name + ":<br>" + description + "</html>");
		}
		addResetMenu(configEntryName, itemDescriptor);
		item.add(configEntryName, BorderLayout.CENTER);

		Class<?> type = itemDescriptor.getType() instanceof Class ? (Class<?>) itemDescriptor.getType() : null;
		String key = itemDescriptor.getItem().keyName();

		if (type == boolean.class)
		{
			JCheckBox checkbox = new JCheckBox();
			checkbox.setSelected(Boolean.TRUE.equals(configManager.getConfiguration(PLUGIN_CONFIG_GROUP, key, boolean.class)));
			checkbox.addActionListener(event -> configManager.setConfiguration(PLUGIN_CONFIG_GROUP, key, checkbox.isSelected()));
			item.add(checkbox, BorderLayout.EAST);
		}
		else if (type == int.class)
		{
			item.add(createIntSpinner(itemDescriptor), BorderLayout.EAST);
		}
		else if (type == double.class)
		{
			item.add(createDoubleSpinner(itemDescriptor), BorderLayout.EAST);
		}
		else if (type == String.class)
		{
			item.add(createTextArea(itemDescriptor), BorderLayout.SOUTH);
		}
		else if (type == Color.class)
		{
			item.add(createColorPicker(itemDescriptor), BorderLayout.EAST);
		}
		else if (type == Keybind.class || type == ModifierlessKeybind.class)
		{
			item.add(createKeybindButton(itemDescriptor), BorderLayout.EAST);
		}
		else if (type != null && type.isEnum())
		{
			item.add(createEnumComboBox(itemDescriptor, type), BorderLayout.EAST);
		}
		else
		{
			item.add(new JLabel("Unsupported setting type"), BorderLayout.EAST);
		}

		return item;
	}

	private JComboBox<Object> createEnumComboBox(ConfigItemDescriptor itemDescriptor, Class<?> type)
	{
		String key = itemDescriptor.getItem().keyName();
		JComboBox<Object> comboBox = new JComboBox<>(type.getEnumConstants());
		Object value = configManager.getConfiguration(PLUGIN_CONFIG_GROUP, key, type);
		comboBox.setSelectedItem(value);
		comboBox.addActionListener(event -> configManager.setConfiguration(PLUGIN_CONFIG_GROUP, key, comboBox.getSelectedItem()));
		return comboBox;
	}

	private JSpinner createIntSpinner(ConfigItemDescriptor itemDescriptor)
	{
		String key = itemDescriptor.getItem().keyName();
		Integer configuredValue = configManager.getConfiguration(PLUGIN_CONFIG_GROUP, key, int.class);
		int value = configuredValue == null ? 0 : configuredValue;

		Range range = itemDescriptor.getRange();
		int min = range == null ? 0 : range.min();
		int max = range == null ? Integer.MAX_VALUE : range.max();
		value = Math.max(min, Math.min(max, value));

		JSpinner spinner = new JSpinner(new SpinnerNumberModel(value, min, max, 1));
		Component editor = spinner.getEditor();
		((JSpinner.DefaultEditor) editor).getTextField().setColumns(SPINNER_FIELD_WIDTH);
		spinner.addChangeListener(event -> configManager.setConfiguration(PLUGIN_CONFIG_GROUP, key, spinner.getValue()));
		return spinner;
	}

	private JSpinner createDoubleSpinner(ConfigItemDescriptor itemDescriptor)
	{
		String key = itemDescriptor.getItem().keyName();
		Double configuredValue = configManager.getConfiguration(PLUGIN_CONFIG_GROUP, key, double.class);
		double value = configuredValue == null ? 0 : configuredValue;

		JSpinner spinner = new JSpinner(new SpinnerNumberModel(value, 0, Double.MAX_VALUE, 0.1));
		Component editor = spinner.getEditor();
		((JSpinner.DefaultEditor) editor).getTextField().setColumns(SPINNER_FIELD_WIDTH);
		spinner.addChangeListener(event -> configManager.setConfiguration(PLUGIN_CONFIG_GROUP, key, spinner.getValue()));
		return spinner;
	}

	private JTextArea createTextArea(ConfigItemDescriptor itemDescriptor)
	{
		String key = itemDescriptor.getItem().keyName();
		JTextArea textArea = new JTextArea();
		textArea.setLineWrap(true);
		textArea.setWrapStyleWord(true);
		textArea.setBorder(BorderFactory.createEmptyBorder(5, 5, 5, 5));
		String value = configManager.getConfiguration(PLUGIN_CONFIG_GROUP, key);
		textArea.setText(value == null ? "" : value);
		textArea.addFocusListener(new FocusAdapter()
		{
			@Override
			public void focusLost(FocusEvent event)
			{
				configManager.setConfiguration(PLUGIN_CONFIG_GROUP, key, textArea.getText());
			}
		});
		return textArea;
	}

	private ColorJButton createColorPicker(ConfigItemDescriptor itemDescriptor)
	{
		String key = itemDescriptor.getItem().keyName();
		String name = itemDescriptor.getItem().name();
		Color existing = configManager.getConfiguration(PLUGIN_CONFIG_GROUP, key, Color.class);
		boolean alphaHidden = itemDescriptor.getAlpha() == null;

		ColorJButton colorPickerButton;
		if (existing == null)
		{
			colorPickerButton = new ColorJButton("Pick a color", Color.BLACK);
		}
		else
		{
			String colorHex = "#" + (alphaHidden ? ColorUtil.colorToHexCode(existing) : ColorUtil.colorToAlphaHexCode(existing)).toUpperCase();
			colorPickerButton = new ColorJButton(colorHex, existing);
		}

		colorPickerButton.setFocusable(false);
		colorPickerButton.addMouseListener(new MouseAdapter()
		{
			@Override
			public void mouseClicked(MouseEvent event)
			{
				RuneliteColorPicker colorPicker = colorPickerManager.create(
					DynamicLineOfSightConfigPanel.this,
					colorPickerButton.getColor(),
					name,
					alphaHidden);
				colorPicker.setLocationRelativeTo(colorPickerButton);
				colorPicker.setOnColorChange(color ->
				{
					colorPickerButton.setColor(color);
					colorPickerButton.setText("#" + (alphaHidden ? ColorUtil.colorToHexCode(color) : ColorUtil.colorToAlphaHexCode(color)).toUpperCase());
				});
				colorPicker.setOnClose(color -> configManager.setConfiguration(PLUGIN_CONFIG_GROUP, key, color));
				colorPicker.setVisible(true);
			}
		});
		return colorPickerButton;
	}

	@SuppressWarnings("unchecked")
	private KeybindButton createKeybindButton(ConfigItemDescriptor itemDescriptor)
	{
		String key = itemDescriptor.getItem().keyName();
		Class<? extends Keybind> type = (Class<? extends Keybind>) itemDescriptor.getType();
		Keybind startingValue = configManager.getConfiguration(PLUGIN_CONFIG_GROUP, key, type);
		KeybindButton button = new KeybindButton(startingValue, type == ModifierlessKeybind.class);
		button.addFocusListener(new FocusAdapter()
		{
			@Override
			public void focusLost(FocusEvent event)
			{
				configManager.setConfiguration(PLUGIN_CONFIG_GROUP, key, button.getValue());
			}
		});
		return button;
	}

	private JPanel createTransferButtons()
	{
		JPanel buttons = new JPanel(new DynamicGridLayout(1, 2, 5, 0));
		buttons.setMinimumSize(new Dimension(PANEL_WIDTH, 0));

		JButton importButton = new JButton("Import");
		importButton.addActionListener(event -> showImportDialog());
		buttons.add(importButton);

		JButton exportButton = new JButton("Export");
		exportButton.addActionListener(event -> showExportDialog());
		buttons.add(exportButton);
		return buttons;
	}

	private static JCheckBox createSectionCheckbox(DynamicLineOfSightConfigTransfer.Section section, boolean selected)
	{
		JCheckBox checkbox = new JCheckBox(section.getName(), selected);
		checkbox.setToolTipText(getSectionTooltip(section.getId()));
		return checkbox;
	}

	private static String getSectionTooltip(String sectionId)
	{
		switch (sectionId)
		{
			case "pvpActivation":
				return "<html>Includes the open-world PvP and PvP minigame activation settings.</html>";
			case "npcLos":
				return "<html>Includes non-default melee/ranged/magic/hybrid NPC definitions and their styling.</html>";
			case "virtualNpc":
				return "<html>Includes the virtual NPC size, all four attack ranges, and styling.</html>";
			case "alwaysShownNpc":
				return "<html>Includes non-default always shown NPC definitions and their styling.</html>";
			default:
				if (sectionId.startsWith("fixedRange"))
				{
					return "<html>Includes this fixed range's attack distance and styling.</html>";
				}
				return null;
		}
	}

	private void showExportDialog()
	{
		JPanel options = new JPanel(new DynamicGridLayout(0, 1, 0, 5));
		options.setBorder(new EmptyBorder(5, 5, 5, 5));
		options.add(new JLabel("Select configurations to export:"));

		Map<DynamicLineOfSightConfigTransfer.Section, JCheckBox> sectionCheckboxes = new LinkedHashMap<>();
		for (DynamicLineOfSightConfigTransfer.Section section : configTransfer.getSections())
		{
			JCheckBox checkbox = createSectionCheckbox(section, configTransfer.isSelectedByDefault(section));
			sectionCheckboxes.put(section, checkbox);
			options.add(checkbox);
		}

		JCheckBox excludeStyling = new JCheckBox("Exclude styling configurations");
		excludeStyling.setToolTipText("Omits outline colors, fill colors, and line widths from every selected section");
		options.add(excludeStyling);

		int result = JOptionPane.showConfirmDialog(
			this,
			options,
			"Export configurations",
			JOptionPane.OK_CANCEL_OPTION,
			JOptionPane.PLAIN_MESSAGE);
		if (result != JOptionPane.OK_OPTION)
		{
			return;
		}

		Set<String> selectedSections = new LinkedHashSet<>();
		for (Map.Entry<DynamicLineOfSightConfigTransfer.Section, JCheckBox> entry : sectionCheckboxes.entrySet())
		{
			if (entry.getValue().isSelected())
			{
				selectedSections.add(entry.getKey().getId());
			}
		}
		if (selectedSections.isEmpty())
		{
			JOptionPane.showMessageDialog(this, "Select at least one configuration section.", "Export configurations", JOptionPane.INFORMATION_MESSAGE);
			return;
		}

		try
		{
			String exported = "```JSON\n" + configTransfer.export(selectedSections, excludeStyling.isSelected()) + "\n```";
			Clipboard clipboard = Toolkit.getDefaultToolkit().getSystemClipboard();
			clipboard.setContents(new StringSelection(exported), null);
			JOptionPane.showMessageDialog(this, "The selected configurations were copied to the clipboard.", "Export configurations", JOptionPane.INFORMATION_MESSAGE);
		}
		catch (RuntimeException ex)
		{
			showTransferError("Unable to export configurations", ex);
		}
	}

	private void showImportDialog()
	{
		Object clipboardContents;
		try
		{
			Clipboard clipboard = Toolkit.getDefaultToolkit().getSystemClipboard();
			clipboardContents = clipboard.getData(DataFlavor.stringFlavor);
		}
		catch (IOException | UnsupportedFlavorException | RuntimeException ex)
		{
			showTransferError("Unable to read text from the clipboard", ex);
			return;
		}

		if (!(clipboardContents instanceof String))
		{
			JOptionPane.showMessageDialog(this, "The clipboard does not contain text.", "Import configurations", JOptionPane.WARNING_MESSAGE);
			return;
		}

		DynamicLineOfSightConfigTransfer.ImportData importData;
		try
		{
			importData = configTransfer.parseImport((String) clipboardContents);
		}
		catch (IllegalArgumentException ex)
		{
			showTransferError("Unable to import configurations", ex);
			return;
		}

		JPanel options = new JPanel(new DynamicGridLayout(0, 1, 0, 5));
		options.setBorder(new EmptyBorder(5, 5, 5, 5));
		options.add(new JLabel("Select configurations to import:"));
		Map<DynamicLineOfSightConfigTransfer.Section, JCheckBox> sectionCheckboxes = new LinkedHashMap<>();
		for (DynamicLineOfSightConfigTransfer.Section section : configTransfer.getSections())
		{
			if (!importData.contains(section))
			{
				continue;
			}

			JCheckBox checkbox = createSectionCheckbox(section, true);
			sectionCheckboxes.put(section, checkbox);
			options.add(checkbox);
		}

		if (sectionCheckboxes.isEmpty())
		{
			String message = "No valid configuration sections were found.";
			if (!importData.getSkippedSections().isEmpty())
			{
				message += "\n\nSkipped sections:\n" + String.join("\n", importData.getSkippedSections());
			}
			JOptionPane.showMessageDialog(this, message, "Import configurations", JOptionPane.WARNING_MESSAGE);
			return;
		}

		if (!importData.getSkippedSections().isEmpty())
		{
			JTextArea skipped = new JTextArea("Invalid sections will be skipped:\n" + String.join("\n", importData.getSkippedSections()));
			skipped.setEditable(false);
			skipped.setOpaque(false);
			skipped.setLineWrap(true);
			skipped.setWrapStyleWord(true);
			skipped.setColumns(36);
			options.add(skipped);
		}

		JCheckBox ignoreStyling = new JCheckBox("Ignore styling configurations");
		ignoreStyling.setToolTipText("Keeps your current outline colors, fill colors, and line widths unchanged");
		options.add(ignoreStyling);

		int result = JOptionPane.showConfirmDialog(
			this,
			options,
			"Import configurations",
			JOptionPane.OK_CANCEL_OPTION,
			JOptionPane.PLAIN_MESSAGE);
		if (result != JOptionPane.OK_OPTION)
		{
			return;
		}

		Set<String> selectedSections = new LinkedHashSet<>();
		for (Map.Entry<DynamicLineOfSightConfigTransfer.Section, JCheckBox> entry : sectionCheckboxes.entrySet())
		{
			if (entry.getValue().isSelected())
			{
				selectedSections.add(entry.getKey().getId());
			}
		}
		if (selectedSections.isEmpty())
		{
			JOptionPane.showMessageDialog(this, "Select at least one configuration section.", "Import configurations", JOptionPane.INFORMATION_MESSAGE);
			return;
		}

		try
		{
			int importedValues = configTransfer.importConfigurations(importData, selectedSections, ignoreStyling.isSelected());
			rebuild();
			JOptionPane.showMessageDialog(this, "Imported " + importedValues + " configuration values.", "Import configurations", JOptionPane.INFORMATION_MESSAGE);
		}
		catch (RuntimeException ex)
		{
			showTransferError("Unable to import configurations", ex);
		}
	}

	private void showTransferError(String title, Exception error)
	{
		String message = error.getMessage();
		if (message == null || message.trim().isEmpty())
		{
			message = error.getClass().getSimpleName();
		}
		JOptionPane.showMessageDialog(this, message, title, JOptionPane.ERROR_MESSAGE);
	}

	private JButton createResetButton()
	{
		JButton resetButton = new JButton("Reset");
		resetButton.addActionListener(event ->
		{
			int result = JOptionPane.showOptionDialog(
				resetButton,
				"Are you sure you want to reset this plugin's configuration?",
				"Are you sure?",
				JOptionPane.YES_NO_OPTION,
				JOptionPane.WARNING_MESSAGE,
				null,
				new String[]{"Yes", "No"},
				"No");

			if (result == JOptionPane.YES_OPTION)
			{
				configManager.setDefaultConfiguration(config, true);
				rebuild();
			}
		});
		return resetButton;
	}

	private void addResetMenu(JLabel label, ConfigItemDescriptor itemDescriptor)
	{
		JPopupMenu popupMenu = new JPopupMenu();
		JMenuItem resetItem = new JMenuItem("Reset");
		resetItem.addActionListener(event ->
		{
			configManager.unsetConfiguration(PLUGIN_CONFIG_GROUP, itemDescriptor.getItem().keyName());
			configManager.setDefaultConfiguration(config, false);
			rebuild();
		});
		popupMenu.add(resetItem);
		label.setComponentPopupMenu(popupMenu);
	}

	private static class FixedWidthPanel extends JPanel
	{
		@Override
		public Dimension getPreferredSize()
		{
			return new Dimension(PluginPanel.PANEL_WIDTH, super.getPreferredSize().height);
		}
	}

	private static class KeybindButton extends JButton
	{
		private Keybind value;

		KeybindButton(Keybind value, boolean modifierless)
		{
			setFocusTraversalKeysEnabled(false);
			setFont(FontManager.getDefaultFont().deriveFont(12.f));
			setValue(value);

			addMouseListener(new MouseAdapter()
			{
				@Override
				public void mouseReleased(MouseEvent event)
				{
					if (event.getButton() == MouseEvent.BUTTON1)
					{
						setValue(Keybind.NOT_SET);
					}
				}
			});

			addKeyListener(new KeyAdapter()
			{
				@Override
				public void keyPressed(KeyEvent event)
				{
					setValue(modifierless ? new ModifierlessKeybind(event) : new Keybind(event));
				}
			});
		}

		Keybind getValue()
		{
			return value;
		}

		void setValue(Keybind value)
		{
			this.value = value == null ? Keybind.NOT_SET : value;
			setText(this.value.toString());
		}
	}
}

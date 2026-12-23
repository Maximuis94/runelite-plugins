# Dynamic line of sight
## Player line of sight
The following lines of sight may be drawn around the player:
- Attack range of the current weapon and style
- Attack range of manual spell casts (attack range of 10)
- Up to 5 customizable attack ranges. E.g., can be used to pre-define various attack ranges of weapon switches.

Each line of sight can be drawn with its own outline and fill color.

### PvM and PvP modes
Each player line of sight has a Line of sight mode setting: PvM only, PvP only, or PvM & PvP. Modes default to PvM only. The selected mode controls both the line of sight and its NPC highlights. For example, setting Max Attack Range to PvP only provides the 10-tile overlay used for PvP without displaying it during PvM.

The PvP activation section controls where PvP-mode lines of sight are enabled. Open-world PvP covers the Wilderness and PvP/Deadman worlds; PvP minigames covers Last Man Standing and Emir's Arena. Both groups are enabled by default. PvP-world overlays can be enabled throughout the world, including safe zones; this does not cause players in safe zones to be highlighted.

When enemy highlighting is enabled for a range in PvP only or PvM & PvP mode, attackable players in range are outlined as well as NPCs. Player highlighting respects the selected PvP areas, actual PvP combat zones, team restrictions, combat-level brackets, and line of sight. NPC-only line of sight features are not affected by these settings.

During Fortis Colosseum trials, the active Myopia tier will be factored into all attack ranges with the exception of the manual spell cast. <br>
Furthermore, a keybind may be defined to allow the player line of sight to be toggled on/off by pressing it. The on/off state is remembered across sessions by default; this can be changed using Remember LoS toggle state in Extra configurations.

### Virtual player line of sight
If the virtual line of sight keybind is configured, the player lines of sight will be drawn as if the player is standing at the location of the cursor while the button is pressed.
![example-virtual-los.png](images/example-virtual-los.png)</br>

## NPC line of sight
NPC lines of sight may be drawn if the option is enabled and you are hovering over an NPC. Selected NPCs can also be 
configured to always show their line of sight, as described below.<br>
Four different lines of sight can be configured, which by default correspond to various combat styles (melee=red, ranged=green, magic=blue and hybrid/typeless=purple). The outline/fill color of these groups can be changed, as well as the line width.<br>
All NPC lines of sight can be configured in the NPC LoS Definitions section. Each NPC is to be formatted as follows: `<NPC_NAME>|<ATTACK_RANGE>` OR `<NPC_ID>|<ATTACK_RANGE>`, as shown in the image below.<br><br>
![example-custom-npc-los.png](images/example-custom-npc-los.png)<br>
_Example of a custom defined NPC line of sight of a corner-trapped, angry guard. The configurations are shown on the right._<br><br>
In order to make an attack range of 1 include diagonal tiles, use 1* instead of 1. <br>

By default, all foes encountered in the TzHaar Fight Caves, the Inferno, TzHaar-Ket-Rak's challenges and Fortis Colosseum have been defined; these definitions can be used as an example.<br>
Additionally, a keybind can be set to make the line of sight only appear while the keybind is pressed. If this is not defined, the lines of sight will always be drawn while hovering over configured NPCs.
A separate keybind can be configured to toggle NPC lines of sight on/off. The on/off state is remembered across sessions by default; this can be changed using Remember LoS toggle state in Extra configurations.<br>

### Always shown NPC lines of sight
Selected NPCs can have their lines of sight drawn without being hovered over. This can be useful when several NPCs threaten tiles at the same time, making it impractical to hover over each NPC individually.<br>
NPCs can be added to the Always shown NPCs list using the same `<NPC_NAME>|<ATTACK_RANGE>` or `<NPC_ID>|<ATTACK_RANGE>` format described above. The `1*` suffix for diagonal melee range is also supported. These lines of sight have their own configurable outline color, fill color, and line width.<br>
The feature can be enabled or disabled using Enable always shown NPC LoS in the Toggles & Keybinds section, without clearing the configured NPC list. It also requires Enable NPC LoS and respects the NPC LoS toggle keybind.<br>
The NPC LoS hold keybind is not required: while the feature is enabled, lines of sight are drawn for all matching NPCs that are currently present and alive.<br>

The always shown NPC list is empty by default, so existing behavior is unchanged.<br> 

### Virtual NPC line of sight
Similar to the virtual player line of sight, a virtual NPC line of sight may also be drawn. Additionally, the virtual NPC line of sight may vary in its size. While drawing, its SW tile is positioned below the cursor while the bound keybind is pressed. Its outline can also be given a custom styling. An example of this is shown below.<br>


![example-virtual-npc-los.png](images/example-virtual-npc-los.png)</br>
_Example of the virtual NPC line of sight that resembles a Javelin colossus behind a pillar_</br></br>

## Configuration sidebar
If Add sidebar panel in Extra configurations is enabled, a sidebar button is added that opens the plugin configuration directly. The sidebar provides the same settings as the regular configuration panel and changes are shared between both panels. This option is disabled by default.<br><br>

### Import/export configurations
The sidebar's Import/export configurations section can copy selected PvP activation, NPC, virtual NPC, always shown NPC, and fixed range configurations to the clipboard and import them later. PvP activation is optional and is not selected by default. Other checkbox and keybind settings are never transferred. Styling can be excluded during export or ignored during import. Exports are automatically wrapped in a fenced code block for sharing on Discord and can be pasted directly into the importer.<br>
Only non-default NPC definitions are exported. Imported NPC definitions are merged into their corresponding lists: existing entries with the same name or numeric ID are removed, and the imported entries are appended at the bottom so they take precedence. Invalid copied sections are not offered for import.<br><br>

## Examples
![debug-los-myopia2-example.png](images/debug-los-myopia2-example.png)</br>
_Example of various pre-defined lines of sight, with Myopia II active_</br></br>

![javelin-colossus-los-example.PNG](images/javelin-colossus-los-example.png)</br>
_Example of the NPC line of sight of a Javelin colossus behind a pillar_</br></br>

![example-dynamic-los-inferno-jal-ak-npc-los.png](images/example-dynamic-los-inferno-jal-ak-npc-los.png)</br>
_Example in which the Jal-Ak line of sight is used to position oneself safely out of its range_</br></br>

![example-dynamic-los-inferno-nibbler-max-range.png](images/example-dynamic-los-inferno-nibbler-max-range.png)</br>
_Example of how the player line of sight can be used to check if a nibbler is in range_</br></br>

![corner-trap-example.png](images/corner-trap-example.png)</br>
_Example of how the virtual player Line of Sight could be used to identify corner traps at a distance_</br></br>

![debug-minimus-npc-los-15-range-example.png](images/debug-minimus-npc-los-15-range-example.png)</br>
_Fictitious example of the NPC line of sight, if Minimus were to have an attack range of 15_</br></br>
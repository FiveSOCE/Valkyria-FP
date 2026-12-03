# ValkyriaFP 0.2.0

Experimental labelled simulated characters. Requires Citizens compatible with the installed Paper version. The plugin uses Citizens temporary player NPCs and keeps character settings in its own config. Real player counts are not inflated.

## Commands
- /fp : character management GUI
- /fp create <id> : create at your location
- /fp edit <id> : edit character
- /fp inventory <id> : edit 36 stored item templates plus six equipment slots
- /fp name <id> <username>
- /fp rank <id> <prefix>
- /fp tag <id> <tag>
- /fp show|hide|remove|move <id>
- /fp list

Rank/tag support ampersand colour codes; use none to clear. Rank and tag are display strings, not actual LuckPerms groups or ValkyriaTags assignments. Inventory editor copies the administrator's held item into a slot with left click, clears it with right click. Items are templates, never given back or transferred to players. Slots 37–42 are helmet, chestplate, leggings, boots, main hand, off hand.

Citizens renders the full player model using its default skin handling. The exact generic skin is not forced. NPC labels remain visible. TAB integration and movement scheduling remain outstanding. No runtime verification yet.

Permission: valkyriafp.admin (OP by default).

[Build status](https://github.com/FiveSOCE/Valkyria-FP/actions)

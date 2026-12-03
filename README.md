# ValkyriaFP 0.3.0
Experimental standalone cinematic actor tool. Paper only; no Citizens or ProtocolLib. Actors are packet-only, unlisted, and visible only to authorized administrators who opt into /fp film. No changes to real player counts or public TAB.

## Commands
- /fp : editor
- /fp film : toggle private cinematic preview
- /fp create <id>
- /fp edit <id>
- /fp inventory <id>
- /fp name <id> <username>
- /fp rank <id> <prefix>
- /fp tag <id> <tag>
- /fp show|hide|remove|move|swing <id>
- /fp list

All character settings persist in config.yml. Inventory templates are copied from the held item with left click and cleared with right click; slots 37–42 represent helmet, chestplate, leggings, boots, main hand, off hand. Rank/tag strings accept ampersand colours. Rank/tag are stored and passed to the profile display component; overhead formatting is not yet implemented. Default client skin is used without forcing a particular texture.

## Status
Native Mojang-mapped reflective packet adapter is experimental. API compilation is not proof of runtime packet compatibility; both 1.21.11 and 26.3 require live testing. Renderer fails closed with a logged diagnostic when mappings differ. Movement paths, scene replay and public integration are not implemented.
[Build status](https://github.com/FiveSOCE/Valkyria-FP/actions)

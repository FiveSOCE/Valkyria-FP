# ValkyriaFP

Experimental simulated characters for Valkyria. Explicit NPC labels, no spoofing server population, no fake join messages.

## Features
- Persistent configurable named armor stand NPCs with player heads.
- Admin GUI to toggle characters.
- Spawn only in loaded chunks, cleanup on shutdown.
- Protected equipment and damage prevention.

## Commands
- /fp : admin GUI
- /fp list
- /fp create <name> : create at your location
- /fp show|hide|remove <name>

Permission: valkyriafp.admin (OP by default).

## Compatibility
Target Paper 1.21.11 through 26.3. Java 21 bytecode; use the Java runtime required by your Paper version.

## Downloads
[Build and release status](https://github.com/FiveSOCE/Valkyria-FP/actions)

## Development status
Initial experimental implementation. Armor stand representation, not full player models. TAB integration, custom skin textures, scheduling and movement are not yet implemented. Runtime testing required.

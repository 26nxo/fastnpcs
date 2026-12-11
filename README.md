# fastnpcs

lightweight npc plugin for spigot 1.8.8, packet based (nms, no protocol lib).

## build

needs jdk 8 and a spigot 1.8.8 build installed in your local maven repo.

    mvn -o clean package

the jar ends up in `target/FastNPCS-1.0.0.jar`.

## install

drop the jar into your server `plugins/` folder.

## commands

    /fastnpcs create <name> [skin]     spawn an npc where you stand
    /fastnpcs remove <name>            delete an npc
    /fastnpcs list                     list every npc
    /fastnpcs info <name>              show an npc's options
    /fastnpcs set <name> <key> <value> change an npc option
    /fastnpcs command add <name> <type> <click> <command...>
    /fastnpcs command remove <name> <index>
    /fastnpcs command list <name>
    /fastnpcs select                   give the selection item
    /fastnpcs import <file>            import a citizens saves.yml
    /fastnpcs reload                   reload config.yml and lang.yml

permission: `fastnpcs.admin` (op by default).

## options

all options live in `config.yml` (defaults) and `npcs.yml` (per npc).

plugin defaults: nameplate, click-type, cooldown, permission, cost,
look-close, talk-close, random-talker, hologram, chat format, skins,
tablist, selection, limits, economy and storage.

per npc: name, location, skin, nameplate-visible, click-type, cooldown,
permission, cost, look-close, talk-close, random-talker, texts, hologram
and a list of click commands (type player/console/bungee, click
left/right/both, permission, cost, cooldown).

## notes

- npcs are fake players sent through packets, they are not real entities.
- skins are fetched from mojang, so creating one needs internet access.
- clicks are detected by hooking the netty pipeline.
- economy cost is only charged when vault is installed.

# fastnpcs

lightweight npc plugin for spigot 1.8.8, packet based (nms, no protocol lib).

## build

needs jdk 8 and a spigot 1.8.8 build installed in your local maven repo.

    mvn clean package

the jar ends up in `target/FastNPCS-1.0.0.jar`.

## install

drop the jar into your server `plugins/` folder.

## commands

    /fastnpcs create <name> [skin]   spawn an npc where you stand
    /fastnpcs remove <name>          delete an npc
    /fastnpcs action <name> <text>   set the click action (message or /command)
    /fastnpcs list                   list every npc
    /fastnpcs reload                 reload lang.yml

permission: `fastnpcs.admin` (op by default).

## notes

- npcs are fake players sent through packets, they are not real entities.
- skins are fetched from mojang, so creating one needs internet access.
- clicks are detected by hooking the netty pipeline.

# Bedrock FPS HUD

Shows Bedrock players their real FPS, average and lows. The game only reports these with "Enable Client Diagnostics" turned on in its Creator settings.

![The FPS line, with average and lows](screenshots/fps-hud.png)

## Install

1. Put the jar from [Releases](../../releases) into the server's `mods` folder, next to Fabric API and Geyser-Fabric.
2. Restart the server.

There is no `.mcpack` to install since 1.5.0: the resource pack for Bedrock players is inside the jar. If you update from an older version, you can delete `Bedrock_FPS_HUD.mcpack` from `config/Geyser-Fabric/packs`.

The older releases, up to 1.4.3, are still there. They need the `.mcpack` that comes with them.

Made for Minecraft 26.4.1.

## Commands

- `/fpshud` turns it on or off
- `/fpshud cus` picks what is in the line

## Build

Needs Java 25. Put a Geyser-Fabric jar into `libs`, then run `./gradlew build`. The mod ends up in `build/libs`.

`pack` is the resource pack, and the build puts it into the mod. The scripts in `tools` generated it. They read Minecraft's own files and have fixed paths in them, so they need changing before they run anywhere else.

## License

[GPL 3.0](LICENSE). See [NOTICE](NOTICE) for what it doesn't cover.

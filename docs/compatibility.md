# Installation and compatibility

[Docs](README.md)

Install matching Firstworks jars on the client and server. Keep saves separate across Minecraft versions. The table lists the loader builds used by the project and the Java runtime for the game.

| Minecraft | Loader | Java | Field Guide |
| --- | --- | --- | --- |
| 1.12.2 | Forge 14.23.5.2864 | 8 | Optional Patchouli |
| 1.16.5 | Forge 36.2.42 | 8 | Optional Patchouli |
| 1.20.1 | Forge 47.4.0 | 17 | Optional Patchouli |
| 1.21.1 | NeoForge 21.1.238 | 21 | Required Patchouli |
| 26.1.2 | NeoForge 26.1.2.110 | 25 | Optional Patchouli |
| 26.2 | NeoForge 26.2.0.93 | 25 | Vanilla written book |

## NeoForge 1.21.1

Firstworks requires NeoForge 21.1.238+ and Patchouli 1.21.1-93+ on both sides. Its optional dependencies are KubeJS 2101.7.2+ and Jade 15.10.5+ on both sides, and JEI 19.43.0+ on clients. Use builds for Minecraft 1.21.1.

## Forge and NeoForge 26.x

Forge 1.12.2 and 1.16.5 use Firstworks copper ore, raw copper and copper ingots. Generate fresh terrain to test the ore. Newer targets use vanilla copper items and textures.

Choose a [copper provider](packmakers/ports.md#copper-from-another-mod) before creating a legacy world. See [port settings](packmakers/ports.md) for Forge and NeoForge 26.x or [build requirements](technical/build.md) for the JDK used by Gradle.

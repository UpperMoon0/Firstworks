# Installation and compatibility

[Docs](README.md)

Install matching Firstworks jars on the client and server. Keep saves separate across Minecraft versions. The table lists the loader builds used by the project and the Java runtime for the game.

| Minecraft | Loader | Java | Field Guide |
| --- | --- | --- | --- |
| 1.12.2 | Forge 14.23.5.2864 | 8 | Optional Patchouli |
| 1.16.5 | Forge 36.2.42 | 8 | Optional Patchouli |
| 1.20.1 | Forge 47.4.0 | 17 | Optional Patchouli |
| 1.21.1 | NeoForge 21.1.238 | 21 | Optional Patchouli |
| 26.1.2 | NeoForge 26.1.2.110 | 25 | Optional Patchouli |
| 26.2 | NeoForge 26.2.0.93 | 25 | Optional GuideME |

JEI is optional on all builds. Firstworks supports Jade on all builds except Forge 1.12.2 and KubeJS on all builds except NeoForge 26.2.

## Field Guide

Craft a Book with Plant Fibre for the Field Guide. Install [GuideME](https://modrinth.com/mod/guideme) on NeoForge 26.2 or [Patchouli](https://modrinth.com/mod/patchouli) on the other builds for illustrated pages and live recipes. Without a reader, the same recipe gives a vanilla written guide. Install the reader on both client and server. The tested GuideME build is [26.2.2-alpha](https://modrinth.com/mod/guideme/version/kCCUXhEU).

Already crafted a written guide? Craft another after adding a reader to get the illustrated edition. Reader-specific books belong to that mod. Back up saves before removing it.

## NeoForge 1.21.1

Use NeoForge 21.1.238+. Optional integrations include Patchouli 1.21.1-93+, KubeJS 2101.7.2+ and Jade 15.10.5+ on both sides, and JEI 19.43.0+ on clients. Use builds for Minecraft 1.21.1.

## Forge and NeoForge 26.x

Forge 1.12.2 and 1.16.5 use Firstworks copper ore, raw copper and copper ingots. Generate fresh terrain to test the ore. Newer targets use vanilla copper items and textures.

Choose a [copper provider](packmakers/ports.md#copper-from-another-mod) before creating a legacy world. See [port settings](packmakers/ports.md) for Forge and NeoForge 26.x or [build requirements](technical/build.md) for the JDK used by Gradle.

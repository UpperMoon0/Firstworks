# Firstworks build matrix

Use Python 3.10+ and point JAVA8_HOME, JAVA17_HOME, JAVA21_HOME and JAVA25_HOME
at JDK directories. Only the selected JDK is needed for one target. If the
matching variable is unset, the wrapper uses JAVA_HOME or Java on PATH.

| Target | Build directory | Gradle | Build JDK | Game Java | Loader |
| --- | --- | --- | --- | --- | --- |
| forge-1.12.2 | forge-1.12.2 | 5.6.4 | 8 | 8 | Forge 14.23.5.2864 |
| forge-1.16.5 | forge-1.16.5 | 8.8 | 17 | 8 | Forge 36.2.42 |
| forge-1.20.1 | forge-1.20.1 | 8.8 | 17 | 17 | Forge 47.4.0 |
| neoforge-1.21.1 | repository root | 9.2.1 | 21 | 21 | NeoForge 21.1.238 |
| neoforge-26.1.2 | neoforge-26.1.2 | 9.5.1 | 25 | 25 | NeoForge 26.1.2.76 |
| neoforge-26.2 | neoforge-26.2 | 9.5.1 | 25 | 25 | NeoForge 26.2.0.93 |

Run from the repository root.

```sh
python scripts/matrix.py forge-1.20.1
python scripts/matrix.py all
python scripts/matrix.py all --verify-only
```

The runner builds sequentially, stops on failure and checks the jar in each
build directory's build/libs. Use --offline with a warm Gradle cache. For direct
Gradle tasks on experimental builds, run the wrapper in that directory and pass
-Ppython=python if the Python 3 executable is named python. On machines where
Vineflower exhausts its heap, try JAVA_TOOL_OPTIONS=-XX:ActiveProcessorCount=2
for the affected invocation.

## Layout and scope

Following [OpenUI-MC](https://github.com/UpperMoon0/OpenUI-MC/tree/17bb72160f4bee3a8647c25abef8aa8e3c7749b0),
keep incompatible Gradle plugins in isolated builds. Firstworks retains its
1.21.1 source tree, test fixtures, artifact name and Jenkins entry point at the
root. Only that build has the full mod. New builds read the root version and add
an experimental suffix. No release jobs have been added.

The five ports register 31 materials and a hand spindle. The two 26.x builds
share Java under shared/neoforge. Forge has separate adapters for MCP, the
1.16.5 Forge packages and the 1.20.1 API. The shared Gradle script runs
scripts/port.py to generate a Java material list, spin counts and duration,
English names, models, textures and seven shapeless recipes under build/generated.
Edit the source resources or the allowlist in the script, never the generated files.
Spinning uses the default recipe at build time. Rope accepts three vanilla strings
or three twine, without mixed stacks or third-party tags. The spindle accepts rope
or crude cordage. Its model is static.

## Source checks

Vanilla reference [MC-Modding-Src at 01087a39](https://github.com/UpperMoon0/MC-Modding-Src/tree/01087a3908d6e14c43de4ecc39cf1d4f5025a8bb)
was inspected per version. No vanilla source is bundled.

- 1.12.2 uses item/Item and item/crafting/ShapelessRecipes, with onItemRightClick,
  onItemUseFinish and object ingredients. The Forge recipe directory is under assets.
- 1.16.5 and 1.20.1 use world/item/Item and crafting/ShapelessRecipe. Forge 1.16.5
  retains legacy class packages. Some 1.20.1 decompiled method names are obfuscated.
  Check signatures against the mapped Forge classpath when changing adapters.
- 1.21.1 Item takes the user in getUseDuration. The existing datapack recipes
  retain object ingredients and an id result.
- Both 26.x versions use InteractionResult, ItemUseAnimation, ClientItem model
  definitions, Ingredient holder sets and ItemStackTemplate results. The generator
  writes ingredient IDs and items/*.json in addition to models/item/*.json.

## Before promoting any experimental jar

- Test a fresh dedicated server and matching client. Check recipe loading, models,
  localization, rejoining and inventory persistence. Use a disposable world.
- Craft rope from three string, then combine rope, flint and stick. Give the player
  two firstworks:retted_fibre, put them in the offhand and hold use with the spindle
  in the main hand. Check for two twine after 32 ticks, one durability consumed,
  early cancellation, full inventory and creative handling.
- Port the remaining survival inputs, blocks and block entities, fluids, automation,
  thermal processing, tools, networking, rendering, configuration, guide and integrations.
  Many materials currently require commands. Existing worlds are unsafe to migrate.
- Add per-version gameplay tests and qualify CI and publishing separately. Jar
  checks cover packaging only. The root GameTests exercise 1.21.1 alone.

# Building Firstworks

[Docs](../README.md) / [Technical reference](README.md)

## Building from a checkout

Use Python 3.10+ and point `JAVA8_HOME`, `JAVA17_HOME`, `JAVA21_HOME` and `JAVA25_HOME`
at JDK directories. Only the selected JDK is needed for one target. If the
matching variable is unset, the wrapper uses `JAVA_HOME` or Java on `PATH`.

| Target | Build directory | Gradle | Build JDK | Game Java | Loader |
| --- | --- | --- | --- | --- | --- |
| forge-1.12.2 | forge-1.12.2 | 5.6.4 | 8 | 8 | Forge 14.23.5.2864 |
| forge-1.16.5 | forge-1.16.5 | 8.8 | 17 | 8 | Forge 36.2.42 |
| forge-1.20.1 | forge-1.20.1 | 8.8 | 17 | 17 | Forge 47.4.0 |
| neoforge-1.21.1 | repository root | 9.2.1 | 21 | 21 | NeoForge 21.1.238 |
| neoforge-26.1.2 | neoforge-26.1.2 | 9.5.1 | 25 | 25 | NeoForge 26.1.2.110 |
| neoforge-26.2 | neoforge-26.2 | 9.5.1 | 25 | 25 | NeoForge 26.2.0.93 |

Use the **Build JDK** for Gradle. The Game Java column gives the target Java version. Forge 1.16.5 uses JDK 17 with `--release 8`. NeoForge 1.21.1 also requires Patchouli 1.21.1-93+ at runtime. Its Gradle build resolves the development dependency.

For example, set a wrapper JDK for one PowerShell session with `$env:JAVA17_HOME = 'C:\path\to\jdk-17'` or in a POSIX shell with `export JAVA17_HOME=/path/to/jdk-17`. Use the JDK directory containing `bin`. Start with network access to resolve wrappers, dependencies and Minecraft artifacts. Run from the repository root.

```sh
python scripts/matrix.py forge-1.20.1
python scripts/matrix.py all
python scripts/matrix.py all --verify-only
```

The runner builds sequentially, stops on failure and checks the jar in each
build directory's `build/libs`. Use `--offline` with a warm Gradle cache. For direct
Gradle tasks on the five ports, run the wrapper in that directory and pass
`-Ppython=python` if the Python 3 executable is named python. On machines where
Vineflower exhausts its heap, try `JAVA_TOOL_OPTIONS=-XX:ActiveProcessorCount=2`
for the affected invocation.

### Outputs and checks

| Build | Jar path |
| --- | --- |
| Full | `build/libs/firstworks-<version>.jar` |
| Other targets | `<target>/build/libs/firstworks-<target>-<version>.jar` |

Substitute the complete target name from the table, such as `neoforge-26.2`. The version comes from [gradle.properties](../../gradle.properties). The [matrix runner](../../scripts/matrix.py) runs each selected wrapper’s `build` task, then reads the jar. `--verify-only` reads existing jars without compiling or running tests. It can pass on stale files. Rebuild after editing code or resources.

The runner checks the entry class Java version, selected metadata, item models and material textures. It checks the root spinning resource, the port spindle class and 14 port recipes, and 26.x item model references. It does not launch Minecraft, fully decode recipes or compare every metadata field.

To run just the Forge regressions, enter `forge-1.12.2`, set `JAVA_HOME` to JDK 8 and run `sh gradlew test -Ppython=python --tests com.nstut.firstworks.HandSpindleTest`. On Windows use `.\gradlew.bat` in place of `sh gradlew`. The matrix-specific JDK environment variables apply only through the Python runner.

For NeoForge 1.21.1, run `sh gradlew runGameTestServer` from the root on JDK 21. Repeat with `-PbucketCompat` for the optional bucket fixtures. These tasks are separate from the matrix.

## Layout and scope

The root project builds NeoForge 1.21.1. Each other target has its own Gradle wrapper so incompatible plugins stay isolated. All six builds read the same version from the root project.

The five ports register materials, ceramics, water barrels, looms, plaster blocks, four manual stations, a spindle, bone and flint tools, a fire starter and primitive tongs. The two 26.x builds
share Java under `shared/neoforge`. Forge has separate adapters for MCP, the
1.16.5 Forge packages and the 1.20.1 API. The shared Gradle script runs
`scripts/port.py` to generate a Java material list,
English names, models, textures and native recipes under `build/generated/port/`.
Edit the source resources or the allowlist in the script, never the generated files.

## Source checks

The loader adapters use the following Minecraft APIs.

- 1.12.2 uses `item/Item` and `item/crafting/ShapelessRecipes`, with onItemRightClick,
  the Forge onUsingTick hook and object ingredients. The Forge recipe directory is under assets.
- 1.16.5 and 1.20.1 use `world/item/Item` and `world/item/crafting/ShapelessRecipe`. Forge 1.16.5
  retains legacy class packages. Some 1.20.1 decompiled method names are obfuscated.
  Check signatures against the mapped Forge classpath when changing adapters.
- 1.21.1 Item takes the user in getUseDuration. The existing datapack recipes
  retain object ingredients and an id result.
- Both 26.x versions use InteractionResult, ItemUseAnimation, ClientItem model
  definitions, Ingredient holder sets and ItemStackTemplate results. The generator
  writes ingredient IDs and items/*.json in addition to models/item/*.json.

# Technical reference

[Docs](../README.md)

| Task | Read |
| --- | --- |
| Choose a JDK, build a jar or locate generated resources | [Building Firstworks](build.md) |
| Trace station state, heat or client feedback | [Station behavior and saved data](runtime.md) |
| Run automated checks or reproduce a client issue | [Testing clients and servers](testing.md) |

## Source map

- [NeoForge 1.21.1](../../src/main/java/com/nstut/firstworks) owns the reference implementation. Start with the [recipe registry](../../src/main/java/com/nstut/firstworks/registry/ModRecipes.java) for serializers and [progression rewrites](../../src/main/java/com/nstut/firstworks/ToolBindingRecipes.java) for changes to vanilla recipes.
- [Shared port code](../../shared/common/java/com/nstut/firstworks) includes [settings](../../shared/common/java/com/nstut/firstworks/PortSettings.java) and [processing definitions](../../shared/common/java/com/nstut/firstworks/ProcessSpec.java). [Port generation](../../scripts/port.py) prepares resources for the loader adapters.
- [Target definitions](../../targets.json) describe runtime versions. [Pinned test dependencies](../../gradle/port-dependencies.json) supply the optional integration checks.

To configure a pack without building the mod, use the [pack maker guide](../packmakers/README.md).

# Questweft Refined Storage for Forge 1.20.1

[Task matrix and play guide](../docs/tasks.md)

Check the [staged Core requirements](../docs/acceptance.md) before choosing a preview. The Core must expose `Processing.registerFluidJobs`. Install Questweft core 0.0.1 for Forge, its required FTB mods, Architectury and Refined Storage 1.12.4. Use the Forge 47.4.21 target and matching loader artifacts on both sides.

Bind one loaded controller or active drive. Choose online, leave Filter blank and set threshold 1 and duration 12000 for ten minutes at 20 TPS. To monitor iron, choose item_stock, set Filter to minecraft:iron_ingot, threshold 10000 and duration 0. Use the main task reference with these Forge-specific rules.

- Managers resolve existing network state without creating missing nodes. A runnable network has one controller. Active node counts exclude its inactive root. Demand uses the network's reported FE/t, which can differ from actual energy extracted.
- Network-wide tasks share one reading per network when multiple endpoints are linked. The four local disk tasks measure one drive at a time. Their `network_` variants count unique disk UUIDs across active drives. Filter by the disk item's resource ID. Unlimited disks have no finite capacity or percentage. Item and fluid stock use the storage cache's default NBT-sensitive stack matching. Patterns count registered patterns offering the requested base item.
- Internal crafting uses the Refined Storage 1.12.4 CraftingNode callback after successful consumption and output handling. Bind the active crafter. Each operation, including a subcraft, contributes once. The first actual input and primary result can be filtered. Leave recipe blank. External processing patterns, imports and cancellations do not count. An ASM contract test checks call ordering and local variable types in the pinned release. Retest the Mixin before upgrading.

Build with JDK 17 and the parent wrapper from this directory. The core must already be published to the chosen Maven repository.

```sh
../gradlew build
../gradlew build -PquestweftMaven=file:///absolute/path/to/new-stage -Pcore_version=0.0.1
```

## Verification

The Forge storage pack GameTest runs AE2 and Refined Storage together on the server. It powers two independent networks for each adapter, verifies that three linked anchors count as two networks, and removes the primary drive to check that stale progress clears. The test covers live network detection. The client editor needs a separate check.

## Multistage crafting test

Run from this directory with JDK 17 and a published core. The acceptance profile excludes packaging.

```sh
../gradlew -Pacceptance runGameTestServer
```

The crafting fixture places a creative controller, a 1K storage block and a crafter. It encodes iron block and ingot unpacking patterns, requests 81 nuggets through the crafting manager and checks nine final operations against one order. The intermediate ingot, manual deposit and unrelated team must give zero order progress.

See [physical transfer acceptance](../docs/upstreams.md#physical-transfer-acceptance) for the barrel setup, retry counts and remaining validation scope.

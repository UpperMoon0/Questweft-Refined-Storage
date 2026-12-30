# Questweft Refined Storage compatibility

This matrix tracks reviewed upstream source and binary availability. An upstream release alone does not establish Questweft support. Each version uses a separate binary. No runtime compatibility is claimed beyond game testing.

| Minecraft | Loader | Upstream tag and artifact | Questweft status |
|---|---|---|---|
| 1.12.2 | Forge | [v1.6.16](https://github.com/refinedmods/refinedstorage/tree/2ed9fc1f7b95ad2e5d2b59eb76cc4576c2c035e6) · [wEzhu0F6](https://modrinth.com/mod/refined-storage/version/wEzhu0F6) | [Experimental adapter](../forge-1.12.2/README.md), [network disk and physical transfer trial](evidence/1.12.2/traffic.md) passed on a dedicated server. Player completion remains unverified |
| 1.16.5 | Forge | [v1.9.18](https://github.com/refinedmods/refinedstorage/tree/ce027b13c7c143368c325d37a60fcfd592c51166) · [ubJGKwUA](https://modrinth.com/mod/refined-storage/version/ubJGKwUA) | [Experimental adapter](../forge-1.16.5/README.md), native editor processing fields round-tripped, [integrated factory scenario](../forge-1.16.5/README.md#integrated-factory-test) passed in a combined development client |
| 1.20.1 | Forge | [v1.12.4](https://github.com/refinedmods/refinedstorage/tree/8ed764669911a5e40c15075bb430d10e4eec483d) · [ZITLFjjf](https://modrinth.com/mod/refined-storage/version/ZITLFjjf) | [Forge target](../forge-1.20.1/README.md), Gradle build, unit tests, two-network and multistage crafting GameTests passed |
| 1.21.1 | NeoForge | [v2.0.13](https://github.com/refinedmods/refinedstorage2/tree/11914804f5de09267891fab43c9680428940b87b) · [sHHQkypn](https://modrinth.com/mod/refined-storage/version/sHHQkypn) | Network lifecycle, transfers and multistage crafting GameTests passed |
| 26.1.2 | NeoForge | [v3.5.0](https://github.com/refinedmods/refinedstorage2/tree/6332d219ad9d68bfe8317058fe975f8bc85606c9) · [l1fy4PmE](https://modrinth.com/mod/refined-storage/version/l1fy4PmE) | [NeoForge target](../neoforge-26.1.2/README.md), 21 JVM tests and controller GameTest passed |

## Refined Storage source notes


* **1.12.2** — Under src/main/java/com/raoulvdberge/refinedstorage, tile/TileController.java:188 checks stored energy and redstone. apiimpl/autocrafting/CraftingManager.java:128 restores tasks, removes cancellations, and iterates tasks by UUID. apiimpl/autocrafting/task/CraftingTask.java:832 returns true both for missing requirements and for successful queue drain. Reject the missing-resource exit. Verify both crafting and processing queues and return of internal item/fluid storage.
* **1.16.5 and 1.20.1** — Under src/main/java/com/refinedmods/refinedstorage/apiimpl, network/Network.java checks loaded state, energy against last usage and redstone. Connection changes are throttled. network/NetworkNodeGraph.java invalidates entries and calls disconnect hooks. Share item/fluid storage caches, distinguish configured demand from extraction, and measure performed exporter transfers after destination acceptance. autocrafting/CraftingManager.java:170/218 removes tasks returning true. autocrafting/task/v6/CraftingTask.java:164/162 drains item and fluid buffers only after all nodes finish. onCancelled also returns resources. Counting those insertions would award cancelled jobs.
* **1.21.1 and 26.1.2** — Under refinedstorage-network/src/main/java/com/refinedmods/refinedstorage/api/network/impl, NetworkImpl.java dispatches add, removal, split and merge to components. storage/StorageNetworkComponentImpl.java adds/removes sources as containers join or leave. Distinguish aggregated storage from disks. node/AbstractNetworkNode.java extracts idle energy when active. node/controller/ControllerNetworkNode.java distinguishes actual storage from active contributions, with a separate display state. Version 3 adds details listeners and a five-tick energy notification interval. The common module's AbstractBaseNetworkNodeContainerBlockEntity.calculateActive includes loaded state, redstone and energy rules. Require network membership as well. ImporterNetworkNode and ExporterNetworkNode delegate to transfer strategies.
* **Modern autocrafting** — refinedstorage-autocrafting-api/.../task/TaskImpl.java:140,240,295 lets cancelled tasks reach COMPLETED after returning internal storage. Network impl/autocrafting/TaskContainer.java:109–117 invokes taskCompleted even on exceptions. Require a successful step, actual completed state, and a non-cancelled snapshot. A toast, task disappearance, or callback alone is insufficient. The common module stores cancellation through TaskSnapshotPersistence in 2.x and TaskSnapshotCodecs in 3.x. Task listeners attach to storage and can intercept inserted resources for external patterns, so task fulfillment alone does not establish manufacture.

### Checks against pinned binaries

The tests below inspect bytecode for the corresponding artifact above. Rerun them when changing a pin. A matching call site alone cannot verify live progress. Compare the [server results and editor captures](acceptance.md#editor-and-chapter-evidence) and the [Forge 1.12.2 disassembly procedure](evidence/1.12.2/topology.md).

| Target | Test | What it checks |
| --- | --- | --- |
| forge-1.12.2 | [CraftTransformerTest](../forge-1.12.2/src/test/java/dev/nstut/questweft/refined_storage/launch/CraftTransformerTest.java) | Check injected completion calls on the transformed class. |
| forge-1.16.5 | [OrderContractTest](../forge-1.16.5/src/test/java/dev/nstut/questweft/refined_storage/OrderContractTest.java) | Both result buffers are checked before terminal return. |
| forge-1.20.1 | [OrderContractTest](../forge-1.20.1/src/test/java/dev/nstut/questweft/refined_storage/OrderContractTest.java) | Both result buffers are checked before terminal return. |
| neoforge-1.21.1 | [InternalCraftContractTest](../neoforge-1.21.1/src/test/java/dev/nstut/questweft/refined_storage/InternalCraftContractTest.java) | Extraction and output processing precede `useIteration`. |
| neoforge-26.1.2 | [InternalCraftContractTest](../neoforge-26.1.2/src/test/java/dev/nstut/questweft/refined_storage/InternalCraftContractTest.java) | Extraction and output processing precede `useIteration`. |

### Adapter hook

In 2.0.13, InternalTaskPattern.step simulates extraction before consuming ingredients, returning outputs and byproducts, and calling useIteration. The mixin uses the executed ingredient list and resolves the pattern provider through AutocraftingNetworkComponent.getProviderByPattern as AutocrafterBlockEntity.lookupProvider does. InternalCraftContractTest checks ordered extraction, output and iteration calls against the pinned jar.

## NeoForge 1.21.1 acceptance

The combined dedicated-server fixture loaded Questweft and all four integrations. It placed a creative controller and a disk drive, bound the drive to an FTB team and measured at least two devices. Removing the drive cleared the recorded progress. This covers one topology and a single active team.

## Physical transfer acceptance

Use a disposable world and the pinned core. Run the Forge 1.16.5 client from its module with `../gradlew -PfactoryTest runClient`. On Forge 1.20.1 run `../gradlew -Pacceptance runGameTestServer` from its module. For NeoForge 1.21.1 run `./gradlew -Pacceptance :neoforge-1.21.1:runGameTestServer` at the repository root. For 26.1.2 run `gradle -p neoforge-26.1.2 -Pacceptance runGameTestServer` with Java 25.

The world fixture connects an importer and exporter to separate barrels. The adapters execute their own transfer code under server control. The harness advances work calls directly to keep retries within one sample window. A full destination refuses two diamonds. A stack of 63 accepts one. Clearing that slot permits one retry. Moving that item through the input again produces gross counts of three in each direction. Removing both devices must clear their sampled traffic. Circulation is valid for transport objectives and proves nothing about manufacturing.

On Forge 1.20.1 the crafting manager reloads the active order through upstream NBT after partial progress. A different task instance must retain the UUID and finish the original order once.

## Remaining acceptance scope

The 1.12.2 transfer hooks have binary contract coverage. The [dedicated server](evidence/1.12.2/traffic.md) also exercised real devices facing vanilla chests. In-session task restoration does not cover a process restart. Additional pack tests must cover chunk unload during active work, proxy exposure of one backing inventory across mods, uptime after topology changes and independent player synchronization.

## Network identity across versions

The 1.12.2, 1.16.5 and 1.20.1 INetworkNode interfaces expose getNetwork. Each needs its own controller and node lookup. The 26.1.2 source retains NetworkNode.getNetwork and the network split and merge callbacks used by the 1.21.1 architecture. The 1.21.1 and 26.1.2 GameTests check network identity on a real creative controller and confirm that removal invalidates it. Other targets need their own network lifecycle checks.

## Legacy internal autocrafting

The Forge 1.12.2 loading plugin targets `CraftingTask.updateCrafting` from 1.6.16. Its hook runs just after removal of a completed iteration, following internal storage extraction, output routing and byproduct insertion. The pattern and resolved ingredients belong to that iteration. The test verifies one insertion against the pinned class, analyzes the transformed method with ASM and verifies that repeated transformation leaves it unchanged. The separate external processing loop is untouched.

Forge 1.16.5 uses `CraftingNode.update` in 1.9.18. A redirect preserves the actual list returned by the performing extraction. The completion callback consumes that list only after the counter advances and before `onSingleDone`. The upstream contract test guards the order of simulation, extraction, output, byproducts, counter advancement and callbacks. Both implementations verify the loaded crafter node against the source network before emitting progress. Neither certifies entire job delivery.

## Refined Storage 2 lifecycle checks

The 1.21.1 and 26.1.2 tests instantiate the pinned Refined Storage `TaskImpl`, `RootStorageImpl` and `LimitedStorageImpl`. A one-slot destination accepts one of two crafted products. One hundred retries leave a single committed pattern and a single pending item. Restoring the upstream task snapshot and expanding storage returns just the pending item. Other cases exercise a completely full destination, manual stock, cancellation before crafting and restoration after cancellation.

These tests exercise the actual upstream task state machine in the JVM. They do not cover world serialization, the live block entity hook or team synchronization.

## Filtering listed jobs

All three Forge pins expose `ICraftingManager.getTasks` and `ICraftingTask.getRequested`. The request has a nullable item stack for fluid jobs. On NeoForge with Refined Storage 2.0.13 and 3.5.0, `AutocraftingNetworkComponentImpl.getStatuses` combines provider lists. `TaskStatus.info().resource()` identifies the top-level request. Matching compares the registered item independent of components. The tests inspect a real blocked `TaskImpl` to distinguish the requested product from missing ingredients and quantity.

## Item movement

The three Forge releases call `INetwork.insertItemTracked` after extraction in the importer update. That method can route part of a stack into crafting before inserting the balance into storage. Count the offered amount minus the returned remainder once. In exporter updates, only a non-simulated `ItemHandlerHelper.insertItem` contributes the accepted difference.

Refined Storage 2.0.13 and 3.5.0 use `ImporterTransferStrategyImpl` with `TransferHelper.transfer`. Its return value excludes the portion returned through fallback storage. `ExporterTransferStrategyImpl` calls `InsertableStorage.insert` first with SIMULATE and then with EXECUTE. The hook observes the second call and checks its action. Both hooks require a matching `NetworkNodeActor` and an item resource. Third-party strategies bypassing these methods are outside coverage.

Pinned bytecode tests verify each redirect and the 1.12.2 transformer. The two NeoForge targets also exercise upstream transfer fallback with simulated acceptance of 32 and real acceptance of 7. The 1.21.1 and [26.1.2 GameTests](../neoforge-26.1.2/README.md#verification) check the installed hooks and device removal on a live controller with test-attached nodes. Other targets require separate gameplay checks. The importer targets the five-argument private overload by full descriptor because the strategy also declares three other methods named transfer.

A two-stage task test pauses after a nested pattern makes two plates, persists the task snapshot and resumes the frame pattern. The pending request still identifies the frame. Both completed patterns remain visible in the final snapshot, with exactly one frame delivered.

## Completed order evidence

On Forge 1.12.2, `CraftingTask.update` can return true on missing ingredients. The transformer requires a non-missing request and full progress in addition to the terminal return. On 1.16.5 and 1.20.1, the v6 task increments `currentStep` in `onSingleDone` and stores it alongside `totalSteps`. Credit requires equal positive counters and a successful return after the item and fluid buffers drain. Cancellation uses a separate removal path. Only the currently loaded root-pattern container on that network may receive the event.

For Refined Storage 2.0.13 and 3.5.0, `TaskImpl.step` can reach COMPLETED after cancellation. A restored completed task returns false. The hook checks the transition and the persisted cancellation flag, empty pending stages and buffers, and a finished internal root pattern producing the requested resource. The upstream snapshot retains completed internal stages only. This proves the final stage, while external intermediate stages may have participated. The task owner must still be an active autocrafter. A missing or relay-only owner receives no credit.

The tests exercise real tasks through partial delivery, repeated blocked ticks, cancellation, snapshot restoration and a two-stage craft.

## Live crafting and team credit

Run from the root with Java 21 for the first command. Use Java 25 and Gradle 9.8 for the second.

```sh
./gradlew -Pacceptance :neoforge-1.21.1:runGameTestServer
gradle -p neoforge-26.1.2 -Pacceptance runGameTestServer
```

Each fixture places a creative controller and an autocrafter. Test code attaches actual importer and exporter nodes with in-memory endpoints to isolate partial acceptance. After importing 32 ingots and exporting 7, the remaining 25 must stay in storage.

The test links the autocrafter to a server-side FTB team. It supplies internal patterns and a two-stage plan directly to the real pattern provider. One request is cancelled. The other converts one iron block to nine ingots and then to 81 nuggets. Both NeoForge targets passed with the following results.

| Evidence | Expected |
| --- | --- |
| Stored iron ingots | 25 |
| Stored iron nuggets | 81 |
| Bound team nugget operations | 9 |
| Bound team completed nugget orders | 1 |
| Intermediate ingot orders | 0 |
| Unrelated team progress | 0 |

The fixture verifies the upstream executor, hook and task progress. It bypasses pattern encoding, the planner and player interaction. A separate phase exercises physical transfer faces. A pair of real clients is needed for a separate synchronization check.

The [Forge 1.20.1 fixture](../forge-1.20.1/README.md#multistage-crafting-test) also passed. It places a creative controller, a crafter and a 1K storage block. It uses encoded patterns and `ICraftingManager.request` so the actual Refined Storage planner selects the stages. A manual deposit and withdrawal earned zero credit. One block yielded 81 nuggets, nine final operations and one completed order, with zero intermediate orders or rival team progress. The Forge fixture also exercises physical importer and exporter faces. Cancellation is covered on NeoForge.

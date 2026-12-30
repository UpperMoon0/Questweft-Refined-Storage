# Forge 1.16.5 storage acceptance

The [dedicated-server log](storage.log.txt) records the run alongside the [loaded mod hashes](mods.sha256). The two adapter jars in that list include disposable fixtures. Keep those jars away from production worlds. The normal build excludes the acceptance source set.

Tested the changes in this evidence commit against Forge module base `050bacd`. The regular Forge build and 13 tests passed, including the ASM checks of pinned call descriptors and counts.

## Results for issues 2 and 3

The 1.9.18 network cancelled a nested nugget order after one committed operation. The retry restored an active task from NBT and produced 81 nuggets. The fixture required ten committed nugget operations including the cancelled partial, one completed root order and zero cross-team credit. A second test dispatched sand to a barrel, manually returned glass by tracked insertion and verified one external order with zero internal glass manufacturing. The fluid order dispatched cobblestone and received 400 then 600 mB of lava. Only the complete return counted. These test patterns model a processing contract with a manual supplier.

| Objective | Meaning |
| --- | --- |
| `questweft_refined_storage:processing_job` | One completed external item order, filtered by requested item. |
| `questweft_refined_storage:fluid_job` | One completed fluid order, filtered by requested fluid. The quantity is orders. |
| `questweft_refined_storage:network_disks`, `network_disk_capacity`, `network_disk_used`, `network_disk_percent` | Active drives on the network, filtered by disk item. Percentage uses total used divided by total capacity. Capacity and use are items or mB according to the selected disk. Existing drive-local tasks retain their scope. |
| `questweft_refined_storage:consumption` | Actual FE debited by the normal controller in 20 completed ticks. The test measured 320 FE, matching the controller change. The creative controller bypasses this debit. |
| `questweft_refined_storage:wireless_users` | Online players in the network's active wireless item manager. |

Two 1k disks were visible, then zero with the connecting cable removed, then two after replacing the cable and calling the network graph's public invalidation method. Direct block replacement alone did not reconnect the drives in an earlier fixture. This verifies the metric across a rebuilt graph. It does not establish automatic reconnection on player placement.

In [ProcessingNode](https://github.com/refinedmods/refinedstorage/blob/ce027b13c7c143368c325d37a60fcfd592c51166/src/main/java/com/refinedmods/refinedstorage/apiimpl/autocrafting/task/v6/node/ProcessingNode.java#L134-L165), a completed step records dispatch into an adjacent handler. [CraftingTask](https://github.com/refinedmods/refinedstorage/blob/ce027b13c7c143368c325d37a60fcfd592c51166/src/main/java/com/refinedmods/refinedstorage/apiimpl/autocrafting/task/v6/CraftingTask.java#L224-L290) accepts matching tracked returns without a manufacturing source. The [pattern interface](https://github.com/refinedmods/refinedstorage/blob/ce027b13c7c143368c325d37a60fcfd592c51166/src/main/java/com/refinedmods/refinedstorage/api/autocrafting/ICraftingPattern.java#L20-L83) exposes inputs, outputs and a task factory ID. It supplies no original machine recipe ID. Orders are therefore attributed by root pattern kind and requested resource. Distinguishing two layouts with identical outputs remains open.

For the callback eligibility review, the pinned [1.9.18 CraftingTask.update](https://github.com/refinedmods/refinedstorage/blob/ce027b13c7c143368c325d37a60fcfd592c51166/src/main/java/com/refinedmods/refinedstorage/apiimpl/autocrafting/task/v6/CraftingTask.java#L165-L196) handles work nodes and final storage drain on separate calls. The nonempty branch invokes node updates and returns false after removal. [OrderContractTest](../../../forge-1.16.5/src/test/java/dev/nstut/questweft/refined_storage/OrderContractTest.java) checks that sequence against the installed dependency. The empty branch can return true once the buffers drain. The internal recipe and completed order are therefore distinct operations. The order hook selects one notification for an internal item, external item or fluid request. It cannot emit two of those for one order.

The [live wireless session](wireless/README.md) used a separate client run. Remaining coverage includes live crafter replacement, automatic reconnection and hidden remote backing stores. [Earlier restart evidence](https://github.com/UpperMoon0/Questweft/blob/8e92c79/docs/evidence/1.16.5/storage/README.md) covers process restarts.

## Physical transfers

The active devices moved two diamonds into storage and encountered a full destination. After one slot became partially available they exported one diamond and retried the other. Circulating one diamond brought both gross totals to three. Removing the devices cleared the sampled totals.

The `questweft_refined_storage:imported_fluids` and `exported_fluids` objectives use mB across the last 20 completed ticks. Import counts executed source drains and export counts executed destination fills. The fixture mounted real devices against test barrel entities exposing Forge fluid tanks. It moved 1,000 mB of water, checked a full sink, opened 200 mB, accepted the remaining 800 mB on retry and circulated 300 mB. The observed totals were 1,300 mB in each direction at tick 292, zero at 312, with no item credit for fluid. Gross circulation is intentional.

## Install the playable chapter

With the server stopped, back up the pack configuration and world. Install the matching 1.16.5 core and adapter on both sides. Copy [0000000000B21600.snbt](../../../forge-1.16.5/examples/chapters/0000000000B21600.snbt) to `config/ftbquests/quests/chapters/`. Check for existing IDs before importing. Keep the 16-digit hexadecimal IDs quoted. A changed ID creates a different objective and existing team progress will remain on the old ID.

Craft a Quest Linker with a compass, iron ingot and redstone. Use it on your own Crafter and run `/questweft links`. The chapter uses `LINKED`, so any of your team's linked sources can contribute. Keep the machine loaded and powered and install the patterns described in the quest book. If progress stalls, check the loaded link, team ownership, actual job source and destination space. Removing a link stops new credit. Completed operations are cumulative and the example sets no rolling time window.

The [saved chapter](0000000000B21600.snbt) and [team ledger](00000000-0000-0010-0000-000000000003.snbt) came from the dedicated test with these exact chapter IDs. The test created its own deterministic team and drove requests using the upstream server API. It did not test every GUI step. The paired negative control team received zero progress.


## Shared barrel and medium identity

The two adapters share a barrel five blocks east and 24 above world spawn. AE2 storage buses face it from east and west. Refined Storage nodes face it from north and south. Both networks reported two active connections throughout. Each `external_targets` reading was one at tick 100, zero at 160 after removal and one at 210 after replacement. When both local item views pointed at that barrel the registered `item_stock` probe reported `STRUCTURE` unavailable, preventing a potentially doubled upstream cache from passing a goal. This covers direct loaded block entities. It does not establish identity across remote bridges.

Mounting a third stack with a copied disk UUID retained two unique 1k disks and 2,000 capacity. Stock was unavailable. One custom tier matched and another returned zero. Stone, an unknown ID, malformed syntax and invalid SNBT gave `FILTER`. Removing a physical drive reduced two disks to one. Replacing it and remounting its original disk restored two. The stale tile stayed unavailable.

A deterministic fake player ran `/questweft pattern` with an empty hand and with the encoded glass pattern. The command returned zero then one. Matching the encoded patterns yielded one nugget order, ten nugget operations, one glass order and one lava order. Using the lava key for glass gave zero. The NBT key test independently checks compound order, list order and numeric types. The command test covers server execution only.

## Reproduce

To verify the recorded results from this adapter root, run `python3 tools/forge-1.16.5/audit.py`.

Run from the adapter root. Use a Gradle-compatible JDK, a Java 8 toolchain, a local Maven repository with the matching core 0.0.1 and cached upstream dependencies.

~~~sh
work=$(mktemp -d)
python3 tools/forge-1.16.5/storage.py "$work/test"
bash gradlew -p "$work/test/forge-1.16.5" --max-workers=2 -Porg.gradle.java.installations.paths="$JAVA8" -PquestweftMaven="$localMaven" --offline reobfJar
~~~

The [staging tool](../../../tools/forge-1.16.5/storage.py) copies the module into a new directory, swaps the development-client launcher for a dedicated-server world tick subscriber and positions the fixture near spawn. See [LegacyFactoryTest](../../../forge-1.16.5/src/acceptance/java/dev/nstut/questweft/refined_storage/LegacyFactoryTest.java) for the tick sequence.

Repeat the same step in the sibling adapter and put both disposable adapter jars from their `test/forge-1.16.5/build/libs` directories on a fresh Forge 36.2.42 server with the dependencies listed in the hash file. Use a fresh disposable flat world, seed 1048576, view distance 3, spawn protection 0, structures disabled, offline mode and loopback only. Set `generator-settings={"biome":"minecraft:plains","layers":[{"block":"minecraft:bedrock","height":1},{"block":"minecraft:dirt","height":2},{"block":"minecraft:grass_block","height":1}],"structures":{"structures":{}}}`. Copy both example chapters to the server as described above. Start with `-Dquestweft.verifyExample=true`, Java 8, two active processors, a 1,100 MiB heap and nogui. No player joins. The fixture uses distinct deterministic test teams. Require all six `EXAMPLE` lines across the two adapters, `QUESTWEFT_AE2_16_OK` and `QUESTWEFT_REFINED_STORAGE_16_OK`, then issue `save-all flush` and `stop`. Do not reuse this world or distribute the instrumented jars.

# Refined Storage on Forge 1.20.1

## Reproduction

The fixture uses Refined Storage 1.12.4 (ZITLFjjf), Minecraft 1.20.1, Forge 47.4.21, FTB Quests 2001.4.22, FTB Library 2001.2.13, FTB Teams 2001.3.2, Architectury 9.2.14 and Questweft 0.0.1. The adapter changes start from `f3858b8`. Use the revision containing this report. The staged core for the final run had SHA-256 `d4a2a8951394061309cc1452a6903f1bcf8f8746772ba89249e4ba5ccf098007`.

Use JDK 17 and a fresh checkout beside Questweft. Run from this adapter’s root. The GameTest server uses a disposable world in `forge-1.20.1/build/run-gameTestServer`. Only write the EULA file if you have accepted the Minecraft EULA.

```bash
(cd ../Questweft && ./gradlew -p forge-1.20.1 --max-workers=2 build)
core=$(cd ../Questweft && python3 tools/forge-1.20.1/stage.py --core-only)
args=(-p forge-1.20.1 --max-workers=2 "-PquestweftMaven=$core")
./gradlew "${args[@]}" build
mkdir -p forge-1.20.1/build/run-gameTestServer
echo eula=true > forge-1.20.1/build/run-gameTestServer/eula.txt
./gradlew "${args[@]}" -Pacceptance -x downloadAssets test runGameTestServer
```

The fixture uses real mod blocks and server FTB tasks. A test-only capability attaches 1,000 mB Forge tanks to barrel faces. The barrels also retain their normal item inventories. The fixture advances the devices’ own work methods directly after network discovery. Flow counts accepted movements in the **last 20 completed game ticks**. A circulated resource contributes again when it crosses a face. A transfer does not prove production.

## Interpretation

* `internal_craft` counts committed internal operations. `internal_units` counts their produced items. `completed_job` still requires an internal final pattern. `processing_order` records a completed external item order and `fluid_jobs` counts one completed fluid order. `fluid_order` records requested mB on final completion. Manual supply can finish an external order. That event proves neither a machine recipe nor the origin of the item.
* Internal crafts and terminal orders can use `questweft_refined_storage:pattern/<uuid>` as the recipe filter. This name UUID uses the UTF-8 SNBT for the encoded pattern tag. It identifies the layout, including slot order and NBT, independently of a vanilla recipe ID.
* `network_disks`, `network_disk_capacity`, `network_disk_used` and `network_disk_percent` aggregate active drives by unique disk UUID. Utilization divides total usage by total capacity. Specify the disk ID and an optional NBT subset, e.g. `refinedstorage:1k_storage_disk{Factory:1b}`. The per-drive tasks use the same selector. This port predates item data components.
* `consumed_energy` measures FE actually debited by the controller over the last 20 completed ticks. `demand` still reports the requested FE per tick. `wireless_clients` counts online players with an open network item session. `external_targets` counts loaded external storage targets by visible backing storage.

## Ownership checks

The pinned `CraftingTask.update` drains both buffers when the node list is empty and can return success at bytecode offset 222. The manufacturing path calls `Node.update` at offset 307 and returns false at 321. These are separate updates. One manufacturing commit shares a token for its operation and item quantity. One fluid order shares a token for the job and its requested volume. The fixture binds an internal operation as a prerequisite for the unit task while a second unit task is already open.

## Observed results

The normal build passed 12 tests. The release jar had no acceptance classes. A fresh GameTest server passed its required scenario. The manager reloaded its NBT after the first operation and restored the same request UUID on a different task instance. The completed order produced 81 nuggets in nine final operations. The dependent unit task moved from zero to 72 while the open task moved from nine to 81. A second request retained one operation on cancellation with zero additional completed orders.

Manual supply completed an external item order. The fluid pattern credited one job and 1,000 mB after 400 then 600 mB, with no early or other-team credit. Replacing the crafter after dispatch and inserting the requested item left order progress unchanged. Both task objects stayed live through the replacement assertion.

Full destination, partial acceptance, retry and circulation checks measured three items and 1,000 mB each way. Two drives had two disks and one tagged match. Split and reconnect yielded zero then one disk. Linked uptime measured 20, zero, then 20 ticks. Two external nodes shared a barrel and counted one target before removal and zero after. Standard controller consumption matched the balance delta of 240 FE across 20 ticks. The creative controller measured zero.

The manager reload occurred inside the server process. This run did not exercise a process restart, chunk unload, wireless clients or simultaneous proxies across different mods.

[Earlier packaged restart evidence](https://github.com/UpperMoon0/Questweft/blob/53f3507cb18e7311e237add3accf038b7bd98a22/docs/evidence/1.20.1/factory/README.md) uses adapter revision `0e11dcf`. The independent and shared-barrel runs resumed a busy order after both a clean stop and a forced exit following an explicit save. They finished with 81 nuggets, one order credit and zero rival credit. Those binaries predate the changes here.

## Play the chapter

Use the matching client and server dependencies above. Back up the pack, stop the server and copy [weft_foundry.snbt](examples/weft_foundry.snbt) to `config/ftbquests/quests/chapters/` on the server. Keep the filename and check for ID collisions beginning with `5A200300000000`. Start the server and open FTB Quests. The three goals are independent team milestones and grant no rewards. Use a Questweft linker on each required block and verify the list with `/questweft links`. Keep linked blocks loaded.

Use a powered network with item storage, fluid storage and a linked crafter. Install two ordinary crafting patterns to unpack an iron block into ingots and an ingot into nine nuggets. Empty the network of ingots and nuggets, supply one iron block and request 81 nuggets. The nine final crafts make 81 items and the request counts once when storage accepts the results.

For the water goal, install an external processing pattern mapping one diamond to 1,000 mB of water. Face the crafter toward an empty inventory to receive the diamond. Supply it, remove any stored water and request 1,000 mB. After dispatch, import the water from a tank through a fluid importer. Only the completed order counts. Manual supply does not prove manufacture.

For the import test, insert these commands before the GameTest invocation above in a new game directory.

```bash
chapters=forge-1.20.1/build/run-gameTestServer/config/ftbquests/quests/chapters
mkdir -p "$chapters"
cp docs/evidence/1.20.1/examples/weft_foundry.snbt "$chapters/"
```

The imported chapter completed all three tasks. The test filled network storage after the first nine nuggets. Nine remained visible 20 ticks after the ninth operation and the job still had no credit. Freeing space let the buffer flush to 81 nuggets with one completed job. The disk choices included the 1k storage disk and excluded iron ingots. Two drives holding copies of a single disk UUID reported one disk with capacity 1,000. The [captured results](acceptance.txt) include the regular build hash and the server log excerpts. The test uses the native FTB chapter loader and server-side team progress. It does not test the chapter layout on a graphical client.

## Invalid storage filters and zero goals

All four local drive probes and all four network probes require a Refined Storage 1.12.4 `IStorageDiskProvider` item. Both selectors additionally support an SNBT subset. Validation precedes the network sample cache so every invalid read preserves its diagnostic, including repeated reads in the same tick.

Reproduce with the same build and chapter import commands above. The [additional server run](filters.txt) reads each registered task probe twice in one tick for iron ingots with and without tags, air, an unknown ID, an invalid ID and malformed SNBT. Each returns unavailable with the FILTER diagnostic. In FTB Quests, an iron ingot filter earns no progress under either an exact-zero or a maximum-zero goal. A valid but absent 4k medium satisfies both goals for installed count, usage and capacity. An absent medium has no finite utilization percentage and satisfies neither percentage goal.

## Selector and linked drive regression

Local and network readings now deduplicate disk UUIDs across all linked drives for a sum. A drive containing a duplicate and a distinct disk contributes only the latter. In the native GameTest, two linked drives with a shared 200-item disk and another 100-item disk measured 300 for the owner on both task types and zero for a rival. Ejection and reinsertion measured 200 and 300. The picker retains disk IDs with optional SNBT subsets up to 512 characters and 16 nesting levels. The editor excludes input filters on orders with no observable input and recipe filters on events with no stable pattern key. Existing encoded pattern keys still filter job, item and fluid orders.

[Server excerpts and regular build hash](Multi02.txt) are from the same import procedure above with the matching core API.

## Pattern provenance, partial fulfillment and mounted inventories

Both internal craft metrics accept the encoded pattern key. They use the exact `CraftingNode.getPattern().getStack()` and loaded executing crafter at the committed `onSingleDone` callback. The internal nine-operation and 81-unit assertions use the encoded iron-ingot pattern. The external fluid order remains incomplete at 400 mB through a crafting-manager NBT round trip. The final 600 mB completes one order. The reload happens in the same server process.

Refined Storage 1.12.4 uses `CraftingTask.onTrackedInsert(ItemStack, int)` and `onTrackedInsert(FluidStack, int)`. Neither includes a producing machine. A tracked manual delivery proves fulfillment only. The fixture also binds and opens a creative wireless grid against a powered network, checks its open session and closes the menu through an offline Forge fake player.

The native test counts three mounts on two distinct block entities with independent Forge inventory wrappers over one shared container as one backing. An absent endpoint contributes nothing. A wrapper which exposes no underlying identity cannot prove an alias. This fixture uses test capabilities on real blocks, without a graphical client, a second storage mod or a process restart.

[Server excerpts and regular build hash](Mounted01.txt) are from the same import procedure above with the matching core API.

## Linked disk utilization in either order

For `SUM`, the disk percentage probes divide the total used space by the total capacity of the unique disk UUIDs. The integer percentage is rounded down once. This requires core's `Metrics.MultiProbe.finish` hook. The ordinary disk count, capacity and used-space probes retain their additive behavior.

The native fixture fills a 1,000-item disk X and installs its copied UUID beside an empty 1,000-item disk Y on a second drive. Standalone readings are 100% and 50%. Both link orders on real FTB tasks must read 50% locally and network-wide, with zero rival progress.

[Server excerpts and regular build hash](Weighted01.txt) are from the same import procedure above with the matching core API.

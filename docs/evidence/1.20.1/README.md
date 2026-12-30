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
* A terminal order can use `questweft_refined_storage:pattern/<uuid>` as the recipe filter. This name UUID uses the UTF-8 SNBT for the encoded pattern tag. It identifies the layout, including slot order and NBT, independently of a vanilla recipe ID.
* `network_disks`, `network_disk_capacity`, `network_disk_used` and `network_disk_percent` aggregate active drives by unique disk UUID. Utilization divides total usage by total capacity. Specify the disk ID and an optional NBT subset, e.g. `refinedstorage:1k_storage_disk{Factory:1b}`. The older per-drive tasks keep their existing selector. This port predates item data components.
* `consumed_energy` measures FE actually debited by the controller over the last 20 completed ticks. `demand` still reports the requested FE per tick. `wireless_clients` counts online players with an open network item session. `external_targets` counts distinct loaded block entity positions facing active external storage nodes.

## Ownership checks

The pinned `CraftingTask.update` drains both buffers when the node list is empty and can return success at bytecode offset 222. The manufacturing path calls `Node.update` at offset 307 and returns false at 321. These are separate updates. One manufacturing commit shares a token for its operation and item quantity. One fluid order shares a token for the job and its requested volume. The fixture binds an internal operation as a prerequisite for the unit task while a second unit task is already open.

## Observed results

The normal build passed 12 tests. The release jar had no acceptance classes. A fresh GameTest server passed its required scenario. The manager reloaded its NBT after the first operation and restored the same request UUID on a different task instance. The completed order produced 81 nuggets in nine final operations. The dependent unit task moved from zero to 72 while the open task moved from nine to 81. A second request retained one operation on cancellation with zero additional completed orders.

Manual supply completed an external item order. The fluid pattern credited one job and 1,000 mB after 400 then 600 mB, with no early or other-team credit. Replacing the crafter after dispatch and inserting the requested item left order progress unchanged. Both task objects stayed live through the replacement assertion.

Full destination, partial acceptance, retry and circulation checks measured three items and 1,000 mB each way. Two drives had two disks and one tagged match. Split and reconnect yielded zero then one disk. Linked uptime measured 20, zero, then 20 ticks. Two external nodes shared a barrel and counted one target before removal and zero after. Standard controller consumption matched the balance delta of 240 FE across 20 ticks. The creative controller measured zero.

The manager reload occurred inside the server process. This run did not exercise a process restart, a full internal output buffer, chunk unload, wireless clients or simultaneous proxies across different mods.

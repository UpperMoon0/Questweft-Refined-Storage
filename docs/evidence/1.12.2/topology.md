# Forge 1.12.2 RS drive replacement and partition

Run the [traffic setup](traffic.md#reproduction) with the third argument `topology`. The [fixture](../../../tools/forge-1.12.2/TrafficTrial.java) uses the pinned modules on an offline loopback server, seed 1122. A creative controller has a directly attached 4k drive and a second 4k drive behind a cable. Removing the cable leaves the remote half without a controller. The test checks the registered probes on both sides and later reinserts the same ejected disk in a replacement drive. It does not check two-controller conflicts, a player's uptime timer or an active crafting job.

## Pinned evidence for 1.6.16

To inspect the same mapped dependency after building, run this from the repo root with JDK 8.

```bash
jar=$(sed -n 's/^Classpath: //p' forge-1.12.2/build/reobfJar/log.txt | grep 'KDvYkUg3-wEzhu0F6_mapped' | head -1)
base=com.raoulvdberge.refinedstorage
javap -classpath "$jar" -p -c "$base.apiimpl.autocrafting.task.CraftingTask" \
  "$base.apiimpl.network.item.NetworkItemHandler" "$base.tile.TileController" \
  "$base.apiimpl.network.node.NetworkNodeImporter" "$base.apiimpl.network.node.NetworkNodeExporter"
```

- `CraftingTask.calculate` reads `ICraftingRequestInfo.getFluid` at bytecode offset 251. `getQuantityPerCraft` reads fluid outputs at 104 and the requested fluid at 145. Fluid requests exist. The current item-only completion hook does not verify their provenance.
- `NetworkItemHandler.open` puts the player's network item into a map at 246. `getItem` reads it at 5 and `close` removes it at 5. This is stronger session evidence than counting transmitters. The current adapter does not measure sessions.
- `TileController.update` uses `IEnergy.extract` first with SIMULATE at 110 and then with PERFORM at 129 on the applicable branch. Demand cannot stand in for the returned debit.
- In `NetworkNodeImporter.update`, 376 simulates insertion, 416 calls `insertFluidTracked` and 445 performs the drain. In `NetworkNodeExporter.update`, 504 and 520 simulate extraction and fill, 546 and 557 perform them. The [later flow and energy test](flow-energy.md) covers these calls. This topology run alone did not check them.

## Results

The [two server logs](topology.txt) cover binaries based on `d1f1cef` with Questweft 0.0.1 core `4e1ec81e`. The control proved the old drive could still return a network count of two after replacement. The corrected adapter checks that the original tile is valid and loaded at its position before resolving any network. The retained reference returned -1 and the new drive reported two. This concerns callers retaining a stale reference. The test does not establish that a player's saved binding retained one.

The physical partition dropped the controller from two disks and 8000 items of capacity to one and 4000. The disconnected side was unavailable. Replacing the cable restored both disks. Ejecting the remote disk, removing the drive and placing an empty replacement each left one disk. Reinstalling the original disk restored the full capacity.

The updated fixture also ran the [invalid selector checks](traffic.md#invalid-disk-filters-and-zero-thresholds) on the connected remote drive before partitioning. All 40 invalid results were unavailable. All eight valid absent-tier results matched expectations. The updated module passed 18 JVM tests.

## Optional disk NBT

The [later dedicated run](disk-nbt.txt) repeated the topology scenario using core `d48b2f5b`. One of the two 4k disks was named Alpha. Both the local and network probes counted exactly one disk and 4000 capacity for `refinedstorage:storage_disk@1{display:{Name:Alpha}}`. A different name returned zero, and the bare tier still counted both disks on the network. Malformed compounds returned -1 across all eight probes. Drive removal, replacement, detached endpoint rejection and cable changes still passed. The updated module passed 21 JVM tests.

An optional SNBT compound selects a subset of stored disk tag fields. Keep the full selector within 512 characters and match numeric types. Local and network aggregates both group selected disks by provider UUID. The tag does not grant access to a disk, change its identity or perform a contents search.

See the [combined shared chest run](shared-chest.md) for external storage on one physical chest, and the [fluid and power run](flow-energy.md) for measured consumption and flow. The shared chest run checked idle wireless clients only.

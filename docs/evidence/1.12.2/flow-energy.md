# Refined Storage fluid flow and measured FE on Forge 1.12.2

Use the [traffic setup](traffic.md#reproduction) with third argument `fluids`. This test uses the pinned 1.6.16 provider, core `d48b2f5b` and a working adapter based on `e4d3dd8`. The [server extract](flow-energy.txt) identifies all binaries. This run covers the adapter's fluid and debit hooks before the later disk filter tests.

The fixture places a finite controller with a full energy store, two drives and one fluid disk. A real importer and water-filtered exporter face two 4000 mB Forge tanks exposed by the test mod. It samples registered probes at the end of each tick on a disposable offline server.

- The controller had 31695 FE at tick 129 and 31635 at tick 149. At a stable 3 FE/tick demand, `consumed_energy` reported 60 FE over the preceding 20 completed ticks. Only the change in stored energy around the controller's actual `IEnergy.extract` call enters the meter. Simulated extraction is forwarded unchanged. The measure excludes direct setter changes such as administrative overrides and depletion by a different API.
- A full output tank accepted none of the initial 1500 mB. Freeing 500 mB let 500 out. Freeing another 1000 cleared the remaining stock. Returning 250 from the sink to the source made it circulate. Both item counters stayed at zero. At tick 950 the source and network were empty and the destination was full.
- `imported_fluid` measures the amount accepted by tracked network insertion. `exported_fluid` measures the target tank's committed fill return. Each uses a separate rolling history from the item counters. The sum of readings over time was 35000 mB-ticks in each direction, exactly 1750 mB over 20 windows for each transfer.

The [pinned bytecode locations](topology.md#pinned-evidence-for-1616) identify the two simulated calls and the two committing paths. These counters require compliant storage handlers. They measure flow and do not prove manufacturing, job completion or delivery to a player.

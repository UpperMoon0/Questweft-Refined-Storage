# One chest shared by ME and RS on Forge 1.12.2

The [control and corrected logs](shared-chest.txt) identify each core, integration and test build. The control used the Questweft AE2 adapter at `461c607`, the RS adapter at `e4d3dd8` and core JAR `0c19e84d`. The first corrected run used core JAR `d48b2f5b` and both working adapters. The physical setup and stock comparisons were the same. The new test mod also checked distinct external target counts and the absence of wireless clients.

Use the [pinned Forge installation](traffic.md#reproduction) with both dependency sets. Build both standalone Forge modules. From the AE2 adapter checkout, run the optional cross-mod test with absolute paths.

```bash
bash tools/forge-1.12.2/proxies/run.sh /path/to/server /path/to/questweft-forge-1.12.2-0.0.1.jar /path/to/Questweft-Refined-Storage/forge-1.12.2
```

The SharedChest fixture runs on loopback port 25783 with a new flat world, seed 1122, and a deterministic offline FakePlayer for block placement. The only inventory is a vanilla chest. A creative energy cell powers an empty ME drive and glass cables. West and north ME storage buses point into the chest. A creative RS controller connects external storage on the east and south faces. The fixture first uses one connection per mod, then two, then removes them in stages. It reads the physical slot, native caches and registered FTB task probes independently.

| Tick | Physical diamonds | Native ME / RS | Corrected ME / RS | External target count ME / RS |
| --- | ---: | --- | --- | --- |
| 140 | 13 | 13 / 13 | 13 / 13 | 1 / 1 |
| 250 | 13 | 26 / 26 | 13 / 13 | 1 / 1 |
| 360 | 7 | 14 / 14 | 7 / 7 | 1 / 1 |
| 470 | 7 | 7 / 7 | 7 / 7 | 1 / 1 |
| 580 | 7 | 0 / 7 | 0 / 7 | 0 / 1 |
| 690 | 7 | 0 / 0 | 0 / 0 | 0 / 0 |

`external_targets` counts loaded adjacent target tiles once per active network. Stock uses the native total and removes equal duplicate contributions from repeated views of a canonical backing. The common single-view case does not enumerate individual storage contents. Unresolved, unloaded or conflicting views make the reading unavailable. Repeated views of vanilla chests use the chest itself. Other capabilities use the core StockIdentity resolver. Providers must expose a shared backing object for distinct proxy tiles. Hidden backing identities, arbitrary double-chest layouts, and overlap between separate networks remain outside this proof. Each provider reports its own network's available stock. These are two views of the same seven diamonds and cannot be summed to infer physical ownership.

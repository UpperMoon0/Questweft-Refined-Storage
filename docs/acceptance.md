# Refined Storage acceptance record

Use the [pinned versions and launch instructions](upstreams.md#physical-transfer-acceptance). Each run needs a disposable game directory. The NeoForge server fixtures run through the loader's development GameTest profile with real controller, autocrafter, importer and exporter blocks and server-side FTB quest tasks. Team records use distinct UUIDs.

| Minecraft | Refined Storage | Source revision | Observed result |
| --- | --- | --- | --- |
| Forge 1.12.2 | 1.6.16 | — | Physical transfer run pending |
| Forge 1.16.5 | 1.9.18 | — | Physical transfer run pending |
| Forge 1.20.1 | 1.12.4 | — | Physical transfer run pending |
| NeoForge 1.21.1 | 2.0.13 | [7b17e6f](https://github.com/UpperMoon0/Questweft-Refined-Storage/commit/7b17e6f) | 1 of 1 passed |
| NeoForge 26.1.2 | 3.5.0 | [7b17e6f](https://github.com/UpperMoon0/Questweft-Refined-Storage/commit/7b17e6f) | 2 of 2 passed |

Look for `Questweft RS physical barrel full partial retry circulation removal passed`. The gross traffic window must read three items in each direction before device removal and zero afterward. The NeoForge fixtures also check an exporter whose sink simulates accepting 32 items but commits only seven. The network retains 25 items.

The autocrafter receives a two-stage plan directly. One cancelled order and one accepted order must produce 81 nuggets, nine final operations and a single completed job on the bound team. No intermediate order or other team may receive credit. The network uses in-memory storage behind physical endpoints. These runs bypass the planner and do not prove disk persistence.

## Outstanding pack scenarios

- Test external processing patterns, manual returns, partial cancellation and interrupted buffers across a full process restart.
- Replace the active autocrafter, remove disks, partition a network and unload linked chunks. Check fresh uptime when the network becomes available again.
- Expose one backing inventory through multiple external storage devices and through AE2. Check attribution and stock totals against the actual inventory.

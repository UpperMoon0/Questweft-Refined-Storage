# Refined Storage acceptance record

Use the [pinned versions and launch instructions](upstreams.md#physical-transfer-acceptance). Each run needs a disposable game directory. The NeoForge server fixtures run through the loader's development GameTest profile with real controller, autocrafter, importer and exporter blocks and server-side FTB quest tasks. Team records use distinct UUIDs.

| Minecraft | Refined Storage | Source revision | Observed result |
| --- | --- | --- | --- |
| Forge 1.12.2 | 1.6.16 | [f3858b8](evidence/1.12.2/traffic.md) | Chest transfers, network disks and 40 invalid selector checks |
| Forge 1.16.5 | 1.9.18 | [050bacd](evidence/1.16.5/README.md) | Passed both transfer directions and a partially cancelled order followed by a retry |
| Forge 1.20.1 | 1.12.4 | [45f5d68](evidence/1.20.1/README.md) | Staged Core trial passed one scenario, including fluid orders and active task reload |
| NeoForge 1.21.1 | 2.0.13 | [e742940](../neoforge-1.21.1/NETWORK.md) | 1 of 1 passed, including external orders and disk totals |
| NeoForge 26.1.2 | 3.5.0 | [e742940](../neoforge-26.1.2/NETWORK.md) | 2 of 2 passed, including external orders and disk totals |

Look for `Questweft RS physical barrel full partial retry circulation removal passed`. The gross traffic window must read three items in each direction before device removal and zero afterward. The NeoForge fixtures also check an exporter whose sink simulates accepting 32 items but commits only seven. The network retains 25 items.

The autocrafter receives a two-stage plan directly. One cancelled order and one accepted order must produce 81 nuggets, nine final operations and a single completed job on the bound team. No intermediate order or other team may receive credit. The network uses in-memory storage behind physical endpoints. These runs bypass the planner and do not prove disk persistence.

The [Forge 1.12.2 partition trial](evidence/1.12.2/topology.md) dropped from two disks to one after a cable break. A retained reference to a replaced drive became unavailable. Reinstalling the disk restored capacity to 8,000 items. The test did not exercise two-controller conflicts or an active crafting job.

The Forge 1.16.5 integrated client ran both storage fixtures together in a fresh flat world with software rendering. The harness called the same server tick methods as the separate client profiles. Look for `QUESTWEFT_RS_FACE_16_OK` for transfer acceptance. One operation had committed at cancellation. The retry must count one order and preserve the original operation.

The Forge 1.20.1 trial used Core SHA-256 `d4a2a8951394061309cc1452a6903f1bcf8f8746772ba89249e4ba5ccf098007`. A separate clean Forge 1.20.1 consumer build passed with Core 0.0.1 from [036ede8](https://github.com/UpperMoon0/Questweft/commit/036ede8), which provides `Processing.registerFluidJobs`. The gameplay results apply to the binaries recorded in the trial.

The [Forge 1.20.1 foundry](evidence/1.20.1/README.md#play-the-chapter) completed all three imported tasks on the server. When storage filled after nine nuggets, the crafter finished nine operations but the order earned no credit. Freeing space let the buffer drain to 81 nuggets and earned one order. Two drives exposing the same disk UUID reported one disk with capacity 1,000.

That trial credited one fluid order only after 400 and 600 mB had returned. The controller lost 240 FE over 20 ticks and the creative controller reported zero. Two storage nodes facing one barrel counted one target. Device work ran directly against test tank capabilities. Wireless clients, simultaneous cross-mod proxies and a full process restart during this trial remain unverified.

The Forge 1.20.1 rerun used the ForgeGradle GameTest server profile with the acceptance classes compiled directly against the same mapped dependencies and a disposable `level-type=minecraft:flat` world. Programmatic block placement bypasses the player event, so the fixture asks the controller to rediscover the new endpoints. The controller runs a planned request with encoded patterns. After an operation it reloads the running order through Refined Storage NBT. Look for `Questweft RS active task UUID restored`. A new instance must finish the same UUID once, with nine credited operations and 81 nuggets.

The [Forge 1.12.2 dedicated trial](evidence/1.12.2/traffic.md) moved three items into a nearly full chest and six more after space opened. The four items returned to the input counted again. These fixtures cover specific device and server paths. They do not exercise a player building a network or resuming a live order after restarting the process.

On both NeoForge versions a controlled sink received an external pattern. The fixture supplied half the result, restored the running task from a snapshot in memory and supplied the rest or cancelled. Only complete orders scored. Two physical drives held 700 of 2,048 items. Disconnecting one left 200 of 1,024. Reconnection restored the total. A copied stack exposing one backing in both drives counted once.

## Editor and chapter evidence

These captures come from separate Core client runs. Follow each record for its versions and setup. The Forge 1.16.5 and 1.20.1 observer images show progress tooltips. The NeoForge logs show local creation and reopening before server submission. Their screenshots illustrate shared Core controls.

| Target | Client evidence | Adapter chapter or server check |
| --- | --- | --- |
| Forge 1.12.2 | 4k disk count [search](https://github.com/UpperMoon0/Questweft/blob/9822a86a5e3b987230e9245530b295babdfb7b6a/docs/evidence/1.12.2/editor/full-4-search.png), [invalid value](https://github.com/UpperMoon0/Questweft/blob/9822a86a5e3b987230e9245530b295babdfb7b6a/docs/evidence/1.12.2/editor/full-4-invalid.png), [scale 2](https://github.com/UpperMoon0/Questweft/blob/9822a86a5e3b987230e9245530b295babdfb7b6a/docs/evidence/1.12.2/editor/full-4-scale2.png) and [setup](https://github.com/UpperMoon0/Questweft/blob/9822a86a5e3b987230e9245530b295babdfb7b6a/docs/evidence/1.12.2/editor/README.md) | [Dedicated probes at e4d3dd8](evidence/1.12.2/topology.md). No workshop import recorded. |
| Forge 1.16.5 | Disk usage [below](https://github.com/UpperMoon0/Questweft/blob/9822a86a5e3b987230e9245530b295babdfb7b6a/docs/evidence/1.16.5/author-nine/below-4.png), [above](https://github.com/UpperMoon0/Questweft/blob/9822a86a5e3b987230e9245530b295babdfb7b6a/docs/evidence/1.16.5/author-nine/above-4.png) and [client limits](https://github.com/UpperMoon0/Questweft/blob/9822a86a5e3b987230e9245530b295babdfb7b6a/docs/evidence/1.16.5/author-nine/README.md) | [Imported chapter and saved ledger](evidence/1.16.5/README.md#install-the-playable-chapter) verified four tasks covering nine internal operations and one each of internal, external and fluid orders. |
| Forge 1.20.1 | Network [unpowered](https://github.com/UpperMoon0/Questweft/blob/9822a86a5e3b987230e9245530b295babdfb7b6a/docs/evidence/1.20.1/submission/observer-6.png), [online](https://github.com/UpperMoon0/Questweft/blob/9822a86a5e3b987230e9245530b295babdfb7b6a/docs/evidence/1.20.1/submission/observer-7.png) and [submission and restart](https://github.com/UpperMoon0/Questweft/blob/9822a86a5e3b987230e9245530b295babdfb7b6a/docs/evidence/1.20.1/submission/README.md) | [Imported foundry](evidence/1.20.1/README.md#play-the-chapter) completed three tasks. [Filter checks at 999af1d](evidence/1.20.1/filters.txt) cover exact and maximum zero. |
| NeoForge 1.21.1 | [Online callback log](https://github.com/UpperMoon0/Questweft/blob/9822a86a5e3b987230e9245530b295babdfb7b6a/docs/evidence/1.21.1/editor-interaction.txt) and [Core numeric error](https://github.com/UpperMoon0/Questweft/blob/9822a86a5e3b987230e9245530b295babdfb7b6a/docs/evidence/1.21.1/invalid-number-3.png) | [Component and network tests](../neoforge-1.21.1/NETWORK.md). No workshop import recorded. |
| NeoForge 26.1.2 | [Online and disk callback log](https://github.com/UpperMoon0/Questweft/blob/9822a86a5e3b987230e9245530b295babdfb7b6a/docs/evidence/26.1.2/editor-interaction.txt) and [Core numeric error](https://github.com/UpperMoon0/Questweft/blob/9822a86a5e3b987230e9245530b295babdfb7b6a/docs/evidence/26.1.2/invalid-number-3.png) | [Component and shared disk tests](../neoforge-26.1.2/NETWORK.md). No workshop import recorded. |

Run `python3 tools/forge-1.16.5/audit.py` from this repository to compare the saved tasks and progress with the dedicated trial. The instrumented test JARs are disposable. The [stock workshop](../examples/README.md) uses different IDs and remains unverified on every port.

## Outstanding pack scenarios

- Test external processing patterns, manual returns, partial cancellation and interrupted buffers across a full process restart.
- Replace the active autocrafter, remove disks during active crafting, partition a network and unload linked chunks. Check fresh uptime when the network becomes available again.
- Expose one backing inventory through multiple external storage devices and through AE2. Check attribution and stock totals against the actual inventory.

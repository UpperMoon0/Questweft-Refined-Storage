# Refined Storage acceptance record

Use the [pinned versions and launch instructions](upstreams.md#physical-transfer-acceptance). Each run needs a disposable game directory. The NeoForge server fixtures run through the loader's development GameTest profile with real controller, autocrafter, importer and exporter blocks and server-side FTB quest tasks. Team records use distinct UUIDs.

| Minecraft | Refined Storage | Source revision | Observed result |
| --- | --- | --- | --- |
| Forge 1.12.2 | 1.6.16 | [f3858b8](evidence/1.12.2/traffic.md) | Chest transfers, network disks and 40 invalid selector checks |
| Forge 1.16.5 | 1.9.18 | [748b7fd](https://github.com/UpperMoon0/Questweft-Refined-Storage/commit/748b7fd) | Passed both transfer directions and a partially cancelled order followed by a retry |
| Forge 1.20.1 | 1.12.4 | [45f5d68](evidence/1.20.1/README.md) | Staged Core trial passed one scenario, including fluid orders and active task reload |
| NeoForge 1.21.1 | 2.0.13 | [84e00ee](../neoforge-1.21.1/NETWORK.md) | 1 of 1 passed, including external orders and disk totals |
| NeoForge 26.1.2 | 3.5.0 | [84e00ee](../neoforge-26.1.2/NETWORK.md) | 2 of 2 passed, including external orders and disk totals |

Look for `Questweft RS physical barrel full partial retry circulation removal passed`. The gross traffic window must read three items in each direction before device removal and zero afterward. The NeoForge fixtures also check an exporter whose sink simulates accepting 32 items but commits only seven. The network retains 25 items.

The autocrafter receives a two-stage plan directly. One cancelled order and one accepted order must produce 81 nuggets, nine final operations and a single completed job on the bound team. No intermediate order or other team may receive credit. The network uses in-memory storage behind physical endpoints. These runs bypass the planner and do not prove disk persistence.

The Forge 1.16.5 integrated client ran both storage fixtures together in a fresh flat world with software rendering. The harness called the same server tick methods as the separate client profiles. Look for `QUESTWEFT_RS_FACE_16_OK` for transfer acceptance. One operation had committed at cancellation. The retry must count one order and preserve the original operation.

The Forge 1.20.1 trial used Core SHA-256 `d4a2a8951394061309cc1452a6903f1bcf8f8746772ba89249e4ba5ccf098007`. A separate clean Forge 1.20.1 consumer build passed with Core 0.0.1 from [036ede8](https://github.com/UpperMoon0/Questweft/commit/036ede8), which provides `Processing.registerFluidJobs`. The gameplay results apply to the binaries recorded in the trial.

The [Forge 1.20.1 foundry](evidence/1.20.1/README.md#play-the-chapter) completed all three imported tasks on the server. When storage filled after nine nuggets, the crafter finished nine operations but the order earned no credit. Freeing space let the buffer drain to 81 nuggets and earned one order. Two drives exposing the same disk UUID reported one disk with capacity 1,000.

That trial credited one fluid order only after 400 and 600 mB had returned. The controller lost 240 FE over 20 ticks and the creative controller reported zero. Two storage nodes facing one barrel counted one target. Device work ran directly against test tank capabilities. Wireless clients, simultaneous cross-mod proxies and a full process restart during this trial remain unverified.

The Forge 1.20.1 rerun used the ForgeGradle GameTest server profile with the acceptance classes compiled directly against the same mapped dependencies and a disposable `level-type=minecraft:flat` world. Programmatic block placement bypasses the player event, so the fixture asks the controller to rediscover the new endpoints. The controller runs a planned request with encoded patterns. After an operation it reloads the running order through Refined Storage NBT. Look for `Questweft RS active task UUID restored`. A new instance must finish the same UUID once, with nine credited operations and 81 nuggets.

The [Forge 1.12.2 dedicated trial](evidence/1.12.2/traffic.md) moved three items into a nearly full chest and six more after space opened. The four items returned to the input counted again. These fixtures cover specific device and server paths. They do not exercise a player building a network or resuming a live order after restarting the process.

On both NeoForge versions a controlled sink received an external pattern. The fixture supplied half the result, restored the running task from a snapshot in memory and supplied the rest or cancelled. Only complete orders scored. Two physical drives held 700 of 2,048 items. Disconnecting one left 200 of 1,024. Reconnection restored the total. A copied stack exposing one backing in both drives counted once.

## Outstanding pack scenarios

- Test external processing patterns, manual returns, partial cancellation and interrupted buffers across a full process restart.
- Replace the active autocrafter, remove disks during active crafting, partition a network and unload linked chunks. Check fresh uptime when the network becomes available again.
- Expose one backing inventory through multiple external storage devices and through AE2. Check attribution and stock totals against the actual inventory.

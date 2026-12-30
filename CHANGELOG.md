# Changelog

## 0.0.1 · Unreleased

- Count duplicate disk UUIDs once on Forge 1.20.1. Verified the [foundry chapter](docs/evidence/1.20.1/README.md#play-the-chapter) through the FTB Quests server loader.

- Count reachable wireless grid menus on each NeoForge network.

- Forge 1.20.1 adds external orders, internal unit counts, network disk totals, fluid traffic and controller energy use. Check the [Core API requirement](docs/acceptance.md) before upgrading.

- Both NeoForge targets now count completed external item and fluid orders separately from internal work. Network disk totals count shared disk backings once.

- Documented Forge 1.16.5 external item and fluid orders, network disk totals, wireless sessions, fluid transfers and FE debits.

- Added gross fluid transfer and actual energy use measurements on both NeoForge ports. See the [task matrix](docs/tasks.md).

- Included the quest book logo and MIT license in each runtime JAR. Builds resolve the matching Core 0.0.1 from the NsTut Maven repository by default.

- Added four [network disk objectives](forge-1.12.2/README.md#network-disks) for Forge 1.12.2, including a chapter loaded by the dedicated-server trial.

- Added a [workshop chapter](examples/README.md) for each supported quest book format, with migration steps and team checks.

- Added physical transfer tests for refusal, partial acceptance, retries, circulation and device removal. Added a Forge 1.20.1 live crafting manager reload test.

- Added a Forge 1.16.5 integrated factory test for cancellation after partial output and successful order retry.

- Added `completed_job` on every build. The 1.21.1 and 26.1.2 GameTests verify cancellation, multistage order credit, operation counts and team isolation in a placed autocrafter.

- Added gross item traffic objectives for all five targets.

- Added optional requested item filters for listed crafting jobs across all five targets.
- Added JVM tests for partial delivery, a full destination, retries and task snapshot restoration with Refined Storage 2.0.13 and 3.5.0.
- Added Forge 1.12.2 and 1.16.5 active network infrastructure, capacity and filtered pattern measurements.
- Added Forge 1.12.2 and 1.16.5 committed crafting hooks and upstream bytecode checks.
- Added 23 server-side Refined Storage measurement tasks for Minecraft 1.21.1 on NeoForge.
- Added native FTB Quests configuration, localized task names and team-bound conditions through Questweft.
- Added team linking, detection scopes and shared measurement identity for NeoForge 1.21.1.
- Added experimental ports for Forge 1.12.2, 1.16.5 and 1.20.1 and NeoForge 26.1.2. See the version guides for task differences.

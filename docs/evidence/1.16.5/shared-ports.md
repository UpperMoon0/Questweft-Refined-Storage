# Shared storage ports on Forge 1.16.5

[ExternalBacking](../../../forge-1.16.5/src/main/java/dev/nstut/questweft/refined_storage/ExternalBacking.java) treats a known network bridge or shared controller port as ambiguous for external stock, even when only one face is currently linked. A bus or cable can expose its controller through several different positions. The network has already added the inventories together by the time Questweft observes it. An unsafe source therefore makes the stock reading unavailable, including a combined SUM. The separate `external_targets` metric describes endpoints and does not establish independent contents.

For a stock goal, expose an independent barrel or standalone tank directly. Remove ambiguous connections from every measured network. Recheck after the network refreshes. Unknown third-party wrappers can still conceal common backing. A registered stock resolver makes its endpoint conservative here since the aggregate lacks per-handler amounts.

## Pinned implementation evidence

* In Create file 3536025, `com.simibubi.create.content.contraptions.fluids.tank.FluidTankTileEntity.getCapability` returns `fluidCapability` for fluids. In the ForgeGradle official 1.16.5 mapping, `lambda$refreshCapability$1` reads the controller's local `tankInventory` at offset 8, or resolves `getControllerTE()` at offsets 15 and 22 and reads that same inventory at 25. Opposite tank segments can therefore share contents. The two portable interface classes wrap moving contraption storage.
* In Mekanism 10.1.2.457, `mekanism.common.tile.multiblock.TileEntityDynamicValve.lambda$getInitialFluidTanks$0` calls `getMultiblock` at offset 1 and `TankMultiblockData.getFluidTanks` at 8. Boiler and thermal evaporation valves also query their multiblocks. The quantum entangloporter uses frequency storage and mechanical pipes can share a fluid network. The matching optional Generators build exposes reactor fluids through ports and turbine condensate through vents.
* Verified all 21 exact switch keys against `assets/<namespace>/blockstates/<path>.json` in the above artifacts, AE2 8.4.7 and Refined Storage Modrinth file ubJGKwUA. A namespace match alone never rejects a block.

## Regression check

[ExternalBackingTest](../../../forge-1.16.5/src/test/java/dev/nstut/questweft/refined_storage/ExternalBackingTest.java) checks each rejected ID and the unresolved block case. Controls include vanilla chests and barrels, standalone Mekanism fluid tanks, and unrelated namespaces with identical paths. Forge 36.2.42, Java 8 toolchain, offline `cleanTest build` passed all 15 tests with zero failures, errors or skips. The new port classification is a unit and bytecode check. The [live grid tests](README.md) cover independent networks, physical barrels, tanks, double chests and actual storage interfaces. See separate installed evidence for the specific structures built in each run.

SHA-256 of the staged core and new adapter

```text
1d358449d4341f622ae01d3f51f6c5f6de0f26a6cc2826486bb062fc9ebf239c  questweft-forge-1.16.5-0.0.1.jar
a8f7e6b9da096b553ccf7c06b97642804cf23ff159f88d13a2ca02451022e2bf  questweft-refined-storage-forge-1.16.5-0.0.1.jar
```

## Installed cross-mod tank check

Run both adapters' dedicated storage fixtures together as before and add Create file 3536025 and Flywheel 3459739 to the server. This [run](shared-ports.txt) used [these installed JARs](shared-ports.sha256), including instrumented storage adapters, the regular core from 7195ffb and no Questweft Create adapter. The dedicated world used the Forge 1.16.5 flat fixture.

Each integration built its own two-block Create tank. Independent powered networks attached to the west face below and the east face above. At tick 310 a single 500 mB fill through the lower capability showed 500 mB through the upper capability. At tick 320 the fluid stock probe on **each** network returned unavailable with reason STRUCTURE. This conservative rule also excludes single Create tanks from external network stock. The same run checked one shared and two distinct ordinary Forge tanks, opposite sides of a barrel, paired chest halves, both network interfaces, topology changes and rival progress. The remaining guarded Mekanism port types have unit and pinned implementation checks, without a paired network test for each port.

# Refined Storage network readings on NeoForge 1.21.1

Bind an active network endpoint and leave the filter empty for the [traffic tasks](examples/traffic.snbt).
Each reads the previous 20 complete server ticks. A duration of zero takes one
reading. Longer durations require consecutive qualifying readings of this rolling window.

* `imported_fluid` and `exported_fluid` measure gross mB on active importers and exporters. Circulation is counted on each crossing. Removed nodes stop contributing. Item counters are separate.
* `consumption` measures FE actually extracted from the energy component. The configured device demand can differ from the extracted amount.

## Verification

JDK 21, NeoForge 21.1.240, RS 2.0.13. From repository root, set `-PquestweftMaven` to a local repository
containing the matching core and run
`bash gradlew --offline --max-workers=1 -Pacceptance :neoforge-1.21.1:runGameTestServer`.
The disposable GameTest server passed 1/1 required tests. The test used a live network
and upstream transfer strategies with controlled fluid endpoints. It imported 1000 mB
water, tried a full destination, exported 250 mB after a larger simulation and verified
750 mB retained. Item readings stayed at 32 in and 7 out. Removing the nodes cleared
their visible readings. A 777 FE extraction registered after the tick ended. The test
checks a lower bound because the network can also draw power. The same suite exercised
full and partial transfers, retry and circulation on physical item barrels. The fluid
endpoints were test storage, so this does not establish compatibility with a specific tank mod.

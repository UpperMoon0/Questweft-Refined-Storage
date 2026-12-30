# Refined Storage network readings on NeoForge 1.21.1

Bind an active network endpoint and leave the filter empty for the [traffic tasks](examples/traffic.snbt).
Each reads the previous 20 complete server ticks. A duration of zero takes one
reading. Longer durations require consecutive qualifying readings of this rolling window.

* `imported_fluid` and `exported_fluid` measure gross mB on active importers and exporters. Circulation is counted on each crossing. Removed nodes stop contributing. Item counters are separate.
* `consumption` measures FE actually extracted from the energy component. The configured device demand can differ from the extracted amount.

For wireless activity use `wireless_users` with an empty filter. Each server player
with an open RS wireless grid menu and an active, reachable context on the
selected network contributes one. The `wireless` reading still counts transmitters.
The meter resolves only loaded endpoints and never requests energy extraction.

## Orders and disks

Use Questweft 0.0.1 with the Processing.registerOutput API for the
[additional examples](examples/orders.snbt). Link the autocrafter that owns the order.
Completed orders accept only output filters. The internal craft task can also
match an input. RS stores a layout and pattern UUID, so the editor omits the
unavailable Minecraft recipe selector.

* `internal_craft` measures individual operations. `completed_job` requires an internal root pattern and counts the order once. The final operation and its order share an identity, so the operation cannot also satisfy a dependent quest it just unlocked.
* `completed_external_job` (item) and `completed_fluid_job` (fluid) each require a completed external root with the requested resource, all iterations sent and received, no outstanding outputs and empty staging storage. A manual return can fulfill the order. Neither task proves a specific machine or recipe. Filters are registry IDs. RS omits completed external stages from its saved snapshot, so a reload after the external stage disappears but before the order finishes cannot certify it. Missing evidence gives no credit.
* `network_disks`, `network_disk_used`, `network_disk_capacity` and `network_disk_percent` aggregate mounted disks across active drives reachable from a powered endpoint. Use an exact disk item ID, such as `refinedstorage:1k_storage_disk`. Multiple references to one repository backing contribute once. Percentage uses total stored divided by total capacity, rounded down. The local disk tasks still refer to a single drive. Both scopes report the amount on an unlimited disk and leave capacity and percentage unavailable. Bare disk IDs match all components.

## Matching mounted disks

Use the matching Questweft 0.0.1 build with StackFilter and Metrics.MultiProbe.
A drive counts each resolved backing once across its matching slots. A linked
sum also excludes copies already observed on an earlier drive, while including
any distinct disks on that same drive. For combined utilization across the whole
network use `network_disk_percent` instead of summing percentages. The existing bare item
ID keeps matching every stack of that item. To restrict the [selection](examples/components.snbt),
append vanilla item components in the filter text. For example,
`refinedstorage:1k_storage_disk[minecraft:enchantment_glint_override=true]` requires
a true glint override, and `refinedstorage:1k_storage_disk[!minecraft:enchantment_glint_override]`
requires the component to be absent. An explicit false value differs from an
absent component. Unspecified components, including storage identity, are ignored.
The filter compares effective component values exactly. Use built-in registries,
at most 512 characters and at most 16 opening brackets, braces or parentheses.
Malformed filters and components requiring unavailable registry data are rejected.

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

A bound autocrafter completed nine internal operations and one multistage order.
The ninth operation unlocked a dependent order task that remained at zero.
For external patterns the test drove RS TaskImpl with the real provider, storage,
autocrafter and a controlled processing sink. It manually supplied half the item or
fluid result, recreated the task from its snapshot, then supplied the rest or
cancelled. The completing orders each credited once. Cancellation, partial supply,
subsequent steps, the internal-only task and another team gained no external credit.
This is an in-memory restore, separate from the packaged restart runs in Questweft.

Two physical drives measured 700/2048 items (34%). Removing the cable reduced this
to 200/1024 (19%). Reconnection restored 700, replacing the second disk reduced it
to 300, and copying the first disk's stack to both drives yielded one backing with
200 items. A creative disk stored 4097 items, with capacity and percentage
unavailable on both the drive and network.

The server test loaded the RS wireless menu and constructed an upstream
WirelessGrid with a controlled item context. Active, inactive and unreachable
states returned the expected connectivity, and the test rejected any forced
chunk resolution or energy drain. A connected human-operated menu was outside
the scope of this test.

Two mounted disks held 200 and 500 items. Their bare item ID selected 700.
Requiring a true glint override selected 200, false selected zero and absence
selected 500. Local readings checked the first drive independently. The editor
rule rejected unknown components and trailing text.

The alias test inserted a copy of the 200-item disk in two slots of the
other drive. Those slots counted as one local disk. With the original
drive already sampled, the copied slots contributed nothing to a linked
sum. Adding a separate 100-item disk to the second drive gave the linked
team 300 through the FTB measurement task and the other team zero.

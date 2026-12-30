# Live wireless session on Forge 1.16.5

The [two-sided log](events.txt) records a Forge client joining a dedicated server over loopback with offline UUID `7bbdb0b1-1967-335b-be5d-3c1a10fe3328`. The [hashes](mods.sha256) list the server jars and the client's mapped mods. The client loaded the matching Core development classes. The jar sets include disposable test code. They are unsuitable for distribution.

The AE2 probe places a Security Station, powered access point facing east and a separate powered network. It charges the wireless terminal, associates it with the station, puts it in WeftA's hand and invokes native item use. The Refined Storage probe binds a creative wireless grid with native item use on a controller and opens it near a transmitter. The second network has its own controller and transmitter.

Each check calls the actual registered objective probe on both networks. The active network reads zero with the inventory menu, one at 10 and 30 ticks after use and zero ten ticks after closing. The control stays at zero. These are native sessions on one live TCP connection. Server-side automation equips and uses the items. This test does not exercise mouse input or a radio range boundary. Forge logged `Not a registry ops` during flat generator parsing and loaded the configured four-layer world.

## Repeat

Stage both adapters with the [storage procedure](../README.md#reproduce). Prepare the corresponding Core 1.16.5 build and a mapped Core author launcher with `client.json`, mapped upstream AE2 8.4.7 and Refined Storage 1.9.18. Use a Forge 36.2.42 server template containing the pinned Core dependencies plus `AE2.jar` and `Refined-Storage.jar`. The runner reads the accepted EULA and copies dependencies into fresh output. It uses one server and one client. The adapter builds use their staged module paths containing `build/libs`. From the AE2 repository run the following with Java 8 and Xvfb.

```sh
xvfb-run -a -s '-screen 0 1000x800x24 -nolisten tcp' python3 -B tools/forge-1.16.5/wireless.py "$template" "$launcher" "$coreModule" "$aeModule" "$rsModule" "$freshOutput"
```

The second server probe runs after the first closes. Require both `WIRELESS` pass markers and a clean save. The runner stops the client after the server shuts down. This run preceded the detached-endpoint and ambiguous-stock checks. It covers the wireless counters.

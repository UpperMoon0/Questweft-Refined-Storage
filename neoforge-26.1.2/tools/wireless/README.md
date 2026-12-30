# Offline wireless session on NeoForge 26.1.2

Use a graphical test display and a Questweft 26.1.2 multiplayer development
profile prepared by Gradle. Supply the generated directory containing
`runClient.json` and `runGameTestServer.json`, matching core and adapter release
jars and the RS jar. The profile includes FTB Quests and its dependencies.

```sh
python3 run.py "$PROFILE" "$CORE" "$RS_ADAPTER" "$RS"
```

The script creates a fresh disposable game directory and unpacks the supplied
core into a private test profile. Test-only classes run from that copy. The
server accepts one deterministic offline player, WeftA, on 127.0.0.1 port 25687.
Each process uses a single active processor and at most 2 GiB of Java heap.

The server places an RS transmitter on a powered controller. It binds a creative
wireless grid with the upstream use-on-block interaction and invokes normal item
use. The test requires the connected server menu and a client-side screen
acknowledgment. A rival team has an independent powered controller. The test
also mounts one physical barrel on three networks to check deduplication,
withdrawal and rival authorization. All physical actions are automated.

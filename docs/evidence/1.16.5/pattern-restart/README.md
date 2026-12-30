# Forge 1.16.5 alternate layouts and fluid order restart

The [dedicated fixture](../../../../tools/forge-1.16.5/PatternRestart.java) runs inside a test-only adapter. See [JAR hashes](jars.sha256) for the exact set. The server ran on loopback with offline mode enabled. No player or client was required.

## Observations

[Boot 1](boot1.log.txt) registered two glass layouts in one crafter alongside a lava layout. Both sand and red sand were stocked. The first RS order selected sand. The fixture checked the actual barrel input, removed it and supplied one glass by tracked insertion. The sand key earned one order and the red sand key earned zero. Removing the winning pattern forced the second order to use red sand. Then the [saved team ledger](progress1.snbt) showed one order per key and two total. Each dispatch verified the selected input. This demonstrates attribution of processing orders with a manual supplier. It cannot establish the manufacturing source of the glass.

The same controller requested 1,000 mB of lava and dispatched cobblestone. After a 400 mB tracked return, the test required one pending order and zero fluid credits. It marked the [chapter](0000000000B22600.snbt) for saving, flushed the save and stopped the server.

[Boot 2](boot2.log.txt) loaded the same save in a fresh JVM without replacing blocks, rebinding or resubmitting. The test verified the order UUID, quantity, encoded pattern key and prior glass progress. At a cumulative 999 mB the original order remained pending with zero credits. The final 1 mB cleared it and earned exactly one matching order. The wrong key and rival team stayed at zero. See the [second ledger](progress2.snbt). The runner compared the chapter bytes across both clean stops. This run covers a normal restart.

## Procedure

From the integration root, stage a fresh copy into an empty parent directory. The test modifies only the staged subscriber. Point `CORE_MAVEN` to a file URI containing the matching Forge development artifact. Use the release core JAR for `CORE_JAR` and the core repository's `tools/forge-1.16.5` directory for `CORE_TOOLS`. The EULA-accepted template must contain Forge 36.2.42, its libraries, the vanilla 1.16.5 server, and the pinned dependency files listed in the manifest. Name the Refined Storage 1.9.18 JAR `Refined-Storage.jar`.

```sh
python3 -B tools/forge-1.16.5/storage.py "$STAGE" --pattern-restart
bash gradlew -p "$STAGE/forge-1.16.5" --offline --max-workers=2 \
    -Porg.gradle.java.installations.paths="$JAVA8" -PquestweftMaven="$CORE_MAVEN" reobfJar
python3 -B tools/forge-1.16.5/pattern_restart.py "$TEMPLATE" "$CORE_TOOLS" \
    "$CORE_JAR" "$STAGE"/forge-1.16.5/build/libs/*0.0.1.jar "$NEW_WORK" --java "$JAVA8/bin/java"
```

Choose nonexistent directories for `STAGE` and `NEW_WORK`. The runner keeps full logs in `NEW_WORK` and writes the excerpts, native task definitions and progress snapshots under `NEW_WORK/proof`. Run `python3 -B tools/forge-1.16.5/audit.py` to verify the checked-in snapshots and both logs.

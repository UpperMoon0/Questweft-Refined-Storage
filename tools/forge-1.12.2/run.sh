#!/usr/bin/env bash
set -euo pipefail
core=$(realpath "${2:?Questweft core JAR}")
server=$(realpath "${1:?prepared Forge installation}")
cd "$(dirname "$0")"
module=../../forge-1.12.2
work=$(mktemp -d "$PWD/trial.XXXXXX")
echo "$work"
grep -qx 'eula=true' "$server/eula.txt"
cp "$server"/{forge-*.jar,minecraft_server*.jar,eula.txt} "$work/"
ln -s "$server/libraries" "$work/libraries"
mkdir "$work"/{classes,mods}
cp "$core" "$module"/build/libs/*-0.0.1.jar "$work/mods/"
cp "$server"/mods/{ftb-library-*,ftb-quests-*,item-filters-*,KDvYkUg3}.jar "$work/mods/"
cp=$(sed -n 's/^Classpath: //p' "$module/build/reobfJar/log.txt" | paste -sd:)
javac -proc:none -cp "$cp" -d "$work/classes" TrafficTrial.java
jar cf "$work/dev.jar" -C "$work/classes" .
java -Xmx512m -cp "$cp" net.md_5.specialsource.SpecialSource --in-jar "$work/dev.jar" --out-jar "$work/mods/trial.jar" --srg-in "$module/build/createMcpToSrg/output.tsrg" --live
mkdir -p "$work/config/ftbquests/normal"
cp -a "$module/examples/chapters" "$work/config/ftbquests/normal/"
echo '{version: 9}' >"$work/config/ftbquests/normal/file.snbt"
cd "$work"
sha256sum mods/*.jar
touch fresh-trial
printf '%s\n' server-ip=127.0.0.1 server-port=25589 online-mode=false level-type=FLAT level-seed=1122 generate-structures=false snooper-enabled=false view-distance=3 >server.properties
fluids=false
if [[ ${3:-} == fluids ]]; then fluids=true; fi
topology=false
if [[ ${3:-} == topology ]]; then topology=true; fi
timeout 150 java -XX:TieredStopAtLevel=1 -XX:ActiveProcessorCount=2 -Xmx1g -Dtrial=true -Dfluids="$fluids" -Dtopology="$topology" -jar forge-*.jar nogui >server.log 2>&1
grep 'TRIAL ' server.log
grep -q 'TRIAL PASS' server.log

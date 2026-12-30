"""Create a disposable dedicated test build from this module's integrated-world fixture."""
from pathlib import Path
import shutil
import sys

root = Path(__file__).resolve().parents[2]
module = root / 'forge-1.16.5'
work = Path(sys.argv[1]).resolve()
work.mkdir()
(work / 'gradle').mkdir()
for script in (root / 'gradle').glob('*.gradle'):
    shutil.copy(script, work / 'gradle')
dest = work / module.name
dest.mkdir()
for name in ('build.gradle', 'settings.gradle'):
    shutil.copy(module / name, dest)
shutil.copytree(module / 'src/main', dest / 'src/main')
fixture = next((module / 'src/acceptance').rglob('LegacyFactoryTest.java'))
text = fixture.read_text()
# Replace only the client menu launcher and player-relative origin. All assertions stay intact.
text = text.replace('import net.minecraft.client.Minecraft;', '').replace('import net.minecraft.client.gui.screen.MainMenuScreen;', '')
text = text.replace('value = Dist.CLIENT', 'value = Dist.DEDICATED_SERVER')
text = text[:text.index('    private static boolean launched;')] + '''    static boolean passed;
    @SubscribeEvent
    public static void server(TickEvent.WorldTickEvent event) throws Exception {
        if (!Boolean.getBoolean("questweft.wireless") && !passed && event.world instanceof ServerWorld && event.phase == TickEvent.Phase.END
                && event.world.dimension() == World.OVERWORLD) run((ServerWorld)event.world);
    }
''' + text[text.index('    static int tick;'):]
origin = 'level.players().get(0).blockPosition().above(6)'
assert text.count(origin) == 1
text = text.replace(origin, 'level.getSharedSpawnPos().above(12).east(12)')
out = next((dest / 'src/main').rglob('LegacyMetrics.java')).parent
if sys.argv[2:] == ["--pattern-restart"]:
    text = text.replace("run((ServerWorld)event.world);", "PatternRestart.run((ServerWorld)event.world);")
    shutil.copy(Path(__file__).with_name("PatternRestart.java"), out)
(out / fixture.name).write_text(text)
shutil.copy(Path(__file__).with_name('WirelessProbe.java'), out)

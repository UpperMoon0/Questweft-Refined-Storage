package dev.nstut.questweft.refined_storage.launch;

import net.minecraftforge.fml.relauncher.IFMLLoadingPlugin;
import java.util.Map;

@IFMLLoadingPlugin.MCVersion("1.12.2")
@IFMLLoadingPlugin.Name("QuestweftRefinedStorageCrafting")
@IFMLLoadingPlugin.SortingIndex(1001)
@IFMLLoadingPlugin.TransformerExclusions("dev.nstut.questweft.refined_storage.launch.")
public final class CraftPlugin implements IFMLLoadingPlugin {
    public String[] getASMTransformerClass() { return new String[]{CraftTransformer.class.getName()}; }
    public String getModContainerClass() { return null; }
    public String getSetupClass() { return null; }
    public String getAccessTransformerClass() { return null; }
    public void injectData(Map<String, Object> data) { }
}

package fr.teamrewind;

import com.mojang.logging.LogUtils;
import fr.teamrewind.net.Net;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;
import org.slf4j.Logger;

/**
 * Point d'entree. Les evenements serveur (RewindServer) et client (ClientEvents, ClientSetup)
 * s'enregistrent tout seuls via @Mod.EventBusSubscriber.
 */
@Mod(TeamRewind.MOD_ID)
public class TeamRewind {
    public static final String MOD_ID = "teamrewind";
    public static final Logger LOGGER = LogUtils.getLogger();

    public TeamRewind() {
        ModLoadingContext ctx = ModLoadingContext.get();
        ctx.registerConfig(ModConfig.Type.COMMON, Config.COMMON_SPEC);
        ctx.registerConfig(ModConfig.Type.CLIENT, Config.CLIENT_SPEC);
        ModSounds.REGISTER.register(FMLJavaModLoadingContext.get().getModEventBus());
        fr.teamrewind.phone.ModItems.REGISTER.register(FMLJavaModLoadingContext.get().getModEventBus());
        Net.init();
    }
}

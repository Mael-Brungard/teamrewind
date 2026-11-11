package fr.teamrewind.phone;

import fr.teamrewind.TeamRewind;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Les objets du mod : le telephone. */
public final class ModItems {
    private ModItems() {}

    public static final DeferredRegister<Item> REGISTER = DeferredRegister.create(ForgeRegistries.ITEMS, TeamRewind.MOD_ID);

    public static final RegistryObject<Item> PHONE = REGISTER.register("phone",
            () -> new PhoneItem(new Item.Properties().stacksTo(1).fireResistant()));

    /** Le telephone apparait dans l'onglet creatif "Outils et utilitaires". */
    @Mod.EventBusSubscriber(modid = TeamRewind.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Tabs {
        private Tabs() {}

        @SubscribeEvent
        public static void onTab(BuildCreativeModeTabContentsEvent e) {
            if (e.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) e.accept(PHONE);
        }
    }
}

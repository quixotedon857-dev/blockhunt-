package com.example.thaiblockhunt;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;

@Mod(ThaiBlockHunt.MODID)
public class ThaiBlockHunt {
    public static final String MODID = "thaiblockhunt";

    public ThaiBlockHunt() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, HuntConfig.SPEC);
        ThaiNames.ensureLoaded(); // creates config/thaiblockhunt_overrides.json on first launch
        Net.register();
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> ClientHooks::registerConfigScreen);
        MinecraftForge.EVENT_BUS.register(HuntManager.class);
    }
}

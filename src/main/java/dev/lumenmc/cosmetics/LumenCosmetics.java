package dev.lumenmc.cosmetics;

import dev.lumenmc.cosmetics.config.LumenCosmeticsConfig;
import dev.lumenmc.cosmetics.hat.HatCommand;
import dev.lumenmc.cosmetics.particles.ParticleCommand;
import dev.lumenmc.cosmetics.particles.ParticleManager;
import dev.lumenmc.cosmetics.typing.TypingService;
import dev.lumenmc.cosmetics.net.CatalogPayload;
import dev.lumenmc.cosmetics.net.TypingStatePayload;
import dev.lumenmc.cosmetics.particles.CatalogService;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;

public class LumenCosmetics implements ModInitializer {
    public static final String ID = "lumencosmetics";
    public static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger(ID);

    @Override
    public void onInitialize() {
        migrateConfig();
        LumenCosmeticsConfig.load();
        PayloadTypeRegistry.clientboundPlay().register(CatalogPayload.TYPE, CatalogPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(TypingStatePayload.TYPE, TypingStatePayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(dev.lumenmc.cosmetics.net.PetCatalogPayload.TYPE, dev.lumenmc.cosmetics.net.PetCatalogPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(dev.lumenmc.cosmetics.net.PetSelectPayload.TYPE, dev.lumenmc.cosmetics.net.PetSelectPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(dev.lumenmc.cosmetics.net.PetCatalogV2Payload.TYPE, dev.lumenmc.cosmetics.net.PetCatalogV2Payload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(dev.lumenmc.cosmetics.net.PetChoosePayload.TYPE, dev.lumenmc.cosmetics.net.PetChoosePayload.CODEC);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            if (LumenCosmeticsConfig.get().particles) CatalogService.send(handler.getPlayer());
        });
        LumenCosmeticsConfig cfg = LumenCosmeticsConfig.get();
        if (cfg.particles) ServerLifecycleEvents.SERVER_STARTING.register(server -> ParticleManager.init());
        if (cfg.nameColors) {
            dev.lumenmc.cosmetics.namecolor.NameColors.load();
            dev.lumenmc.cosmetics.namecolor.NameTags.init();
        }
        if (cfg.typing) TypingService.init();
        dev.lumenmc.cosmetics.pets.PetService.guard();
        if (cfg.pets) dev.lumenmc.cosmetics.pets.PetService.init();
        CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, environment) -> {
            if (cfg.hat) HatCommand.register(dispatcher);
            if (cfg.particles) ParticleCommand.register(dispatcher);
            if (cfg.pets) dev.lumenmc.cosmetics.pets.PetCommand.register(dispatcher);
            if (cfg.nameColors) dev.lumenmc.cosmetics.namecolor.NameColorCommand.register(dispatcher);
        });
    }

    /** Copies pre-0.3.0 config (mod id "cosmetics") once; safe to call from both entrypoints. */
    public static void migrateConfig() {
        try {
            var copied = dev.lumenmc.cosmetics.config.ConfigMigration.migrate(net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir());
            if (!copied.isEmpty()) LOGGER.info("Migrated old config: {}", copied);
        } catch (java.io.IOException | RuntimeException e) {
            LOGGER.error("Could not migrate old config", e);
        }
    }
}

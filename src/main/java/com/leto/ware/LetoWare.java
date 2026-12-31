package com.leto.ware;

import com.leto.ware.command.CommandManager;
import com.leto.ware.config.ConfigManager;
import com.leto.ware.hud.HudManager;
import com.leto.ware.module.ModuleManager;
import com.leto.ware.theme.ThemeManager;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class LetoWare implements ClientModInitializer {

    public static final String NAME = "LetoWare";
    /** Read from fabric.mod.json, so the running jar is always what it says. */
    public static final String VERSION = FabricLoader.getInstance().getModContainer("letoware")
            .map(container -> container.getMetadata().getVersion().getFriendlyString())
            .orElse("dev");
    public static final Logger LOG = LoggerFactory.getLogger("LetoWare");

    private static LetoWare instance;

    private ModuleManager modules;
    private ConfigManager config;
    private ThemeManager themes;
    private HudManager hud;
    private CommandManager commands;

    public static LetoWare get() {
        return instance;
    }

    public static MinecraftClient mc() {
        return MinecraftClient.getInstance();
    }

    @Override
    public void onInitializeClient() {
        instance = this;
        themes = new ThemeManager();
        modules = new ModuleManager();
        hud = new HudManager();
        commands = new CommandManager();
        config = new ConfigManager();

        modules.init();
        themes.init();
        hud.init();
        // Modules are constructed before the client exists on some load orders;
        // binding here keeps enable-time code (Fullbright and friends) from
        // dereferencing a null client while the config is restored.
        com.leto.ware.module.Module.bindClient();
        config.load();

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            // Modules cache the client in a static field; classes touched during
            // mod init load before the client exists, so the binding is refreshed
            // on the first tick that has one.
            com.leto.ware.module.Module.bindClient();
            com.leto.ware.hud.HudEditor.tick(client);
            if (client.player == null || client.world == null) {
                return;
            }
            // One world snapshot per tick; every render module reads it instead
            // of calling world.getEntities() itself.
            com.leto.ware.util.EntityCache.refresh(client);
            // Tick order matters: modules read the world, HUD reads module state.
            modules.onTick();
            hud.onTick();
            com.leto.ware.util.SkinPack.tick(client);
            com.leto.ware.util.PacketQueue.tick();
            com.leto.ware.util.InputPoller.tick(client);
        });

        // After entities: world geometry has been submitted, so line/quads buffers
        // flushed here land on top of the terrain without depth fighting.
        net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents.AFTER_ENTITIES.register(ctx -> {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.player == null || client.world == null) {
                return;
            }
            net.minecraft.client.render.Camera camera = client.gameRenderer.getCamera();
            // One camera resolve and one buffer flush per frame instead of one per
            // primitive; every module draws inside this bracket.
            com.leto.ware.util.EntityCache.refresh(client);
            com.leto.ware.render.Projection.beginFrame(camera);
            com.leto.ware.render.Render3D.beginFrame(camera);
            try {
                modules.onRender3D(new net.minecraft.client.util.math.MatrixStack(),
                        camera,
                        client.getRenderTickCounter().getTickProgress(false));
            } finally {
                com.leto.ware.render.Render3D.endFrame();
            }
        });

        Runtime.getRuntime().addShutdownHook(new Thread(() -> config.save(), "LetoWare-config-save"));
        LOG.info("{} {} loaded. {} modules.", NAME, VERSION, modules.all().size());
    }

    public ModuleManager modules() {
        return modules;
    }

    public ConfigManager config() {
        return config;
    }

    public ThemeManager themes() {
        return themes;
    }

    public HudManager hud() {
        return hud;
    }

    public CommandManager commands() {
        return commands;
    }
}

package com.leto.ware.module;

import com.leto.ware.LetoWare;
import com.leto.ware.gui.ClickGUI;
import com.leto.ware.gui.HudEditor;
import com.leto.ware.modules.combat.*;
import com.leto.ware.modules.exploit.*;
import com.leto.ware.modules.misc.*;
import com.leto.ware.modules.movement.*;
import com.leto.ware.modules.player.*;
import com.leto.ware.modules.render.*;
import com.leto.ware.modules.world.*;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.Camera;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.network.packet.Packet;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public final class ModuleManager {

    private final List<Module> modules = new ArrayList<>();
    private final Map<Category, List<Module>> byCategory = new EnumMap<>(Category.class);

    public ClickGUI clickGui;
    public HudEditor hudEditor;

    public void init() {
        // combat
        register(new KillAura());
        register(new LegitAura());
        register(new AimAssist());
        register(new AutoCrystal());
        register(new AutoAnchor());
        register(new AutoMace());
        register(new AutoSpear());
        register(new ElytraTarget());
        register(new AutoTotem());
        register(new AutoSwap());
        register(new AutoArmor());
        register(new AutoPot());
        register(new AutoGapple());
        register(new Criticals());
        register(new Reach());
        register(new HitBox());
        register(new Velocity());
        register(new TriggerBot());
        register(new AntiBot());
        register(new Backtrack());
        register(new BowAimbot());
        register(new Surround());
        register(new HoleFiller());
        register(new TargetStrafe());
        register(new AutoTrap());
        register(new AutoWeb());
        register(new AutoCity());
        register(new AutoSword());
        register(new AutoLog());
        register(new AutoCart());
        register(new AntiAim());
        // movement
        register(new Sprint());
        register(new Speed());
        register(new Fly());
        register(new NoFall());
        register(new Step());
        register(new LongJump());
        register(new Scaffold());
        register(new Jesus());
        register(new NoSlow());
        register(new InventoryMove());
        register(new ElytraFly());
        register(new FastLadder());
        register(new SafeWalk());
        register(new AirJump());
        register(new Spider());
        register(new Strafe());
        register(new ElytraBoost());
        register(new ElytraStep());
        register(new BoatFly());
        register(new EntitySpeed());
        register(new AutoWalk());
        register(new AutoMLG());
        register(new Parkour());
        // render
        register(new ESP());
        register(new Tracers());
        register(new Nametags());
        register(new Chams());
        register(new XRay());
        register(new Fullbright());
        register(new StorageESP());
        register(new ItemESP());
        register(new HoleESP());
        register(new Trajectories());
        register(new Predictions());
        register(new ChinaHat());
        register(new Halo());
        register(new Trail());
        register(new FreeCam());
        register(new NoRender());
        register(new CameraTweaks());
        register(new AspectRatio());
        register(new BlockOutline());
        // skins
        register(new SwordSkin());
        register(new SpearSkin());
        register(new AxeSkin());
        register(new ShieldSkin());
        register(new BowSkin());
        register(new TotemSkin());
        register(new com.leto.ware.modules.render.BlockSkin());
        register(new com.leto.ware.modules.render.PlayerModel());
        register(new HitFX());
        register(new JumpFX());
        register(new Wings());
        register(new Pets());
        register(new Emotes());
        register(new Capes());
        register(new CustomSky());
        register(new ShaderHUD());
        register(new KillEffects());
        register(new TargetESP());
        register(new BlockESP());
        register(new HandGlow());
        register(new JumpCircles());
        register(new AttackEffect());
        register(new ViewModel());
        register(new Accessories());
        register(new Crosshair());
        register(new Zoom());
        register(new MaceSkin());
        register(new CustomSkin());
        // player
        register(new AutoTool());
        register(new FastPlace());
        register(new FastBreak());
        register(new ChestStealer());
        register(new AutoRespawn());
        register(new AntiAFK());
        register(new NoHurtCam());
        register(new AutoFish());
        register(new AutoEat());
        register(new FastUse());
        register(new AutoLogin());
        register(new NoRotate());
        register(new AutoReconnect());
        register(new MiddleClick());
        register(new AutoSign());
        register(new AutoEnchant());
        register(new KillSay());
        register(new LogoutSpots());
        register(new HighwayBuilder());
        // world
        register(new Ambience());
        register(new AutoTunnel());
        register(new Nuker());
        register(new AutoFarm());
        register(new Builder());
        register(new Waypoints());
        register(new AutoMinePlayer());
        register(new SeedCracker());
        // misc
        register(new DiscordRPC());
        register(new Spammer());
        register(new FakePlayer());
        register(new com.leto.ware.modules.misc.BypassInfo());
        register(new Timer());
        register(new NameProtect());
        register(new AntiCrash());
        register(new PingSpoof());
        register(new Achievements());
        register(new AutoSell());
        register(new Radio());
        // exploit / bypasses
        register(new Disabler());
        register(new PacketFly());
        register(new Blink());
        register(new Phase());
        register(new NoClip());
        register(new AntiHunger());
        register(new NoKick());
        register(new FastMine());
        register(new FakeLag());

        clickGui = new ClickGUI();
        hudEditor = new HudEditor();

        for (Category category : Category.values()) {
            byCategory.computeIfAbsent(category, c -> new ArrayList<>());
        }
        modules.sort(Comparator.comparing(Module::name));
        LetoWare.get().hud().registerAll();
    }

    public void register(Module module) {
        modules.add(module);
        byCategory.computeIfAbsent(module.category(), c -> new ArrayList<>()).add(module);
    }

    public List<Module> all() {
        return modules;
    }

    public List<Module> of(Category category) {
        return byCategory.getOrDefault(category, List.of());
    }

    public <T extends Module> T get(Class<T> type) {
        for (Module module : modules) {
            if (type.isInstance(module)) {
                return type.cast(module);
            }
        }
        throw new IllegalStateException("module not registered: " + type.getSimpleName());
    }

    public Module byName(String name) {
        for (Module module : modules) {
            if (module.name().equalsIgnoreCase(name) || module.name().replace(" ", "").equalsIgnoreCase(name)) {
                return module;
            }
        }
        return null;
    }

    public boolean isEnabled(Class<? extends Module> type) {
        for (Module module : modules) {
            if (type.isInstance(module)) {
                return module.enabled();
            }
        }
        return false;
    }

    // ---------------------------------------------------------------- dispatch

    public void onTick() {
        for (Module module : modules) {
            if (!module.enabled()) {
                continue;
            }
            try {
                module.onTick();
            } catch (RuntimeException e) {
                LetoWare.LOG.error("tick failed in {}", module.name(), e);
                module.setEnabled(false);
            }
        }
    }

    public void onInput(ClientPlayerEntity player) {
        for (Module module : modules) {
            if (!module.enabled()) {
                continue;
            }
            try {
                module.onInput(player);
            } catch (RuntimeException e) {
                LetoWare.LOG.error("input failed in {}", module.name(), e);
            }
        }
    }

    public void onRender3D(MatrixStack matrices, Camera camera, float tickDelta) {
        for (Module module : modules) {
            if (!module.enabled()) {
                continue;
            }
            try {
                module.onRender3D(matrices, camera, tickDelta);
            } catch (RuntimeException e) {
                LetoWare.LOG.error("render3d failed in {}", module.name(), e);
            }
        }
    }

    public void onRender2D(DrawContext ctx, float tickDelta) {
        com.leto.ware.render.Projection.beginFrame(
                net.minecraft.client.MinecraftClient.getInstance().gameRenderer.getCamera());
        for (Module module : modules) {
            if (!module.enabled()) {
                continue;
            }
            try {
                module.onRender2D(ctx, tickDelta);
            } catch (RuntimeException e) {
                LetoWare.LOG.error("render2d failed in {}", module.name(), e);
            }
        }
    }

    public void onPacketSend(Packet<?> packet) {
        for (Module module : modules) {
            if (module.enabled()) {
                module.onPacketSend(packet);
            }
        }
    }

    public void onPacketReceive(Packet<?> packet) {
        for (Module module : modules) {
            if (module.enabled()) {
                module.onPacketReceive(packet);
            }
        }
    }

    /** Polled by InputPoller on the press edge, never on the held state. */
    public boolean onKey(int key) {
        boolean consumed = false;
        if (key == GLFW.GLFW_KEY_RIGHT_SHIFT) {
            ClickGUI.open();
            return true;
        }
        for (Module module : modules) {
            if (module.bind() == key) {
                module.onKey(key);
                module.toggle();
                consumed = true;
            }
        }
        return consumed;
    }

    /** Middle click is not a bind: it is a fixed action several modules share. */
    public void middleClick() {
        MiddleClick module = get(MiddleClick.class);
        if (module.enabled()) {
            module.onMiddleClick();
        }
    }

    public void notifyToggle(Module module, boolean on) {
        LetoWare.get().hud().onModuleToggle(module, on);
    }
}

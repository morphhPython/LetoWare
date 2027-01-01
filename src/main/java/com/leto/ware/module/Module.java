package com.leto.ware.module;

import com.leto.ware.LetoWare;
import com.leto.ware.bypass.Bypass;
import com.leto.ware.bypass.ServerProfile;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.EnumSetting;
import com.leto.ware.setting.KeySetting;
import com.leto.ware.setting.MultiSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.setting.Setting;
import com.leto.ware.setting.StringSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.Camera;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.network.packet.Packet;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

public abstract class Module {

    protected static MinecraftClient mc = MinecraftClient.getInstance();

    /**
     * Re-binds the cached client. Module classes are loaded while the mod
     * initialises, which on some load orders happens before MinecraftClient
     * exists - the field then stays null until this runs.
     */
    public static void bindClient() {
        if (mc == null) {
            mc = MinecraftClient.getInstance();
        }
    }

    private final String name;
    private final String description;
    private final Category category;
    protected final List<Setting<?>> settings = new ArrayList<>();

    /** Per-module override for the anti-cheat the limits are taken from. */
    private EnumSetting<ServerProfile> bypass;

    private int bind = GLFW.GLFW_KEY_UNKNOWN;
    private boolean enabled;
    private boolean favourite;

    protected Module(String name, String description, Category category) {
        this.name = name;
        this.description = description;
        this.category = category;
    }

    // ---------------------------------------------------------------- lifecycle

    public void onEnable() {
    }

    public void onDisable() {
    }

    public void onTick() {
    }

    /**
     * Movement-input hook, called from KeyboardInput.tick before the player moves.
     * Modules that need to override a key (SafeWalk sneaking, NoClip velocity)
     * have to act here: onTick runs after the movement tick, and anything written
     * to the input or the velocity then is overwritten by the next vanilla tick.
     */
    public void onInput(ClientPlayerEntity player) {
    }

    public void onRender3D(MatrixStack matrices, Camera camera, float tickDelta) {
    }

    public void onRender2D(net.minecraft.client.gui.DrawContext ctx, float tickDelta) {
    }

    public void onPacketSend(Packet<?> packet) {
    }

    public void onPacketReceive(Packet<?> packet) {
    }

    public void onKey(int key) {
    }

    /**
     * True for modules that should turn off the moment their bind is released
     * (hold-to-use) instead of staying toggled. InputPoller checks this on key-up.
     */
    public boolean holdBind() {
        return false;
    }

    // ---------------------------------------------------------------- toggling

    public void toggle() {
        setEnabled(!enabled);
    }

    public void setEnabled(boolean state) {
        if (this.enabled == state) {
            return;
        }
        this.enabled = state;
        if (state) {
            try {
                onEnable();
            } catch (RuntimeException e) {
                LetoWare.LOG.error("{} failed to enable", name, e);
                this.enabled = false;
                return;
            }
            LetoWare.get().modules().notifyToggle(this, true);
        } else {
            try {
                onDisable();
            } catch (RuntimeException e) {
                LetoWare.LOG.error("{} failed to disable", name, e);
            }
            LetoWare.get().modules().notifyToggle(this, false);
        }
        LetoWare.get().config().markDirty();
    }

    public boolean enabled() {
        return enabled;
    }

    // ---------------------------------------------------------------- bypass

    /**
     * Opt-in anti-cheat selector.
     *
     * <p>Only modules that actually branch on the profile get one. A dropdown
     * that changes nothing is worse than no dropdown: it advertises a bypass
     * that does not exist. Modules that expose their bypass as a <em>mode</em>
     * (Velocity, NoSlow, Criticals) already name the technique directly and do
     * not need a profile either.
     */
    protected final void withBypass() {
        if (bypass != null) {
            return;
        }
        bypass = new EnumSetting<>("Profile",
                "Anti-cheat this module tunes its limits for. Auto reads the server address.",
                ServerProfile.AUTO);
        settings.add(bypass);
    }

    /**
     * The anti-cheat profile this module must obey. A per-module choice wins;
     * otherwise the address-derived profile is used.
     */
    public ServerProfile profile() {
        if (bypass == null) {
            return Bypass.profile();
        }
        ServerProfile chosen = bypass.get();
        return chosen == null || chosen == ServerProfile.AUTO ? Bypass.profile() : chosen;
    }

    public EnumSetting<ServerProfile> bypassSetting() {
        return bypass;
    }

    /**
     * Resolves the profile for a module by type. Static helpers in the movement
     * and combat packages have no instance but still have to honour the selector
     * the user set on that module, not just the global default.
     */
    public static ServerProfile profileOf(Class<? extends Module> type) {
        Module module = LetoWare.get() == null ? null : LetoWare.get().modules().get(type);
        return module == null ? Bypass.profile() : module.profile();
    }

    // ---------------------------------------------------------------- settings

    protected BoolSetting bool(String name, String description, boolean value) {
        BoolSetting s = new BoolSetting(name, description, value);
        settings.add(s);
        return s;
    }

    protected NumberSetting number(String name, String description, double value, double min, double max, double step) {
        NumberSetting s = new NumberSetting(name, description, value, min, max, step);
        settings.add(s);
        return s;
    }

    protected NumberSetting number(String name, String description, double value, double min, double max, double step, String suffix) {
        NumberSetting s = new NumberSetting(name, description, value, min, max, step, suffix);
        settings.add(s);
        return s;
    }

    protected <E extends Enum<E>> EnumSetting<E> mode(String name, String description, E value) {
        EnumSetting<E> s = new EnumSetting<>(name, description, value);
        settings.add(s);
        return s;
    }

    @SafeVarargs
    protected final <E extends Enum<E>> MultiSetting<E> multi(String name, String description, E... defaults) {
        MultiSetting<E> s = new MultiSetting<>(name, description, defaults);
        settings.add(s);
        return s;
    }

    protected StringSetting string(String name, String description, String value) {
        StringSetting s = new StringSetting(name, description, value);
        settings.add(s);
        return s;
    }

    protected KeySetting key(String name, String description) {
        KeySetting s = new KeySetting(name, description, GLFW.GLFW_KEY_UNKNOWN);
        settings.add(s);
        return s;
    }

    public List<Setting<?>> settings() {
        return settings;
    }

    // ---------------------------------------------------------------- accessors

    public String name() {
        return name;
    }

    public String description() {
        return description;
    }

    public Category category() {
        return category;
    }

    public int bind() {
        return bind;
    }

    public void setBind(int bind) {
        this.bind = bind;
        LetoWare.get().config().markDirty();
    }

    public boolean favourite() {
        return favourite;
    }

    public void setFavourite(boolean favourite) {
        this.favourite = favourite;
    }

    public String suffix() {
        return "";
    }

    public String displayName() {
        return name;
    }

    // ---------------------------------------------------------------- helpers

    protected ClientPlayerEntity player() {
        return mc.player;
    }

    protected boolean inGame() {
        return mc.player != null && mc.world != null;
    }

    protected Vec3d eyePos(Entity entity) {
        return entity.getEyePos();
    }
}

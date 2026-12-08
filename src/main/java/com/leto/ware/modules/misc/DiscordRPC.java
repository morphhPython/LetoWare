package com.leto.ware.modules.misc;

import com.leto.ware.LetoWare;
import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.NumberSetting;
import com.leto.ware.setting.StringSetting;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;

/**
 * Discord rich presence over the local IPC pipe.
 *
 * Card, top to bottom:
 *
 * <pre>
 * LetoWare 1.0.0            (activity name)
 * user: &lt;account&gt;
 * ip: &lt;server&gt;
 * [ to buy - telegram @horuqe ]
 * </pre>
 *
 * One worker thread owns the pipe and it only ever writes.
 *
 * The previous build read the pipe on a second thread to catch Discord closing
 * it. {@code RandomAccessFile} keeps one file pointer and every read/write is
 * synchronized on the handle, so the reader sat inside a blocking
 * {@code readFully} holding the monitor and the writer never got in - the card
 * froze on its first update, and when the write was issued from the game thread
 * (older builds) the whole game froze with it. Verified on this machine: a
 * blocked reader plus a write from another thread never returns.
 *
 * Discord does not require the client to read: the handshake and every activity
 * update are writes, and a dead pipe is detected by the write itself failing or
 * by the pipe disappearing from the namespace. Both are cheap checks on the
 * worker, never on the game thread.
 */
public class DiscordRPC extends Module {

    private static final String DEFAULT_APP_ID = "1006301974075035679";
    private static final String SHOP_URL = "https://t.me/horuqe";
    private static final String SHOP_LABEL = "to buy - telegram @horuqe";

    private final StringSetting appId = new StringSetting("App ID",
            "Discord application id.", DEFAULT_APP_ID);
    private final StringSetting imageKey = new StringSetting("Image key",
            "Rich presence asset key shown on the left. Empty = no image.", "leto");
    private final NumberSetting interval = number("Interval",
            "Seconds between presence refreshes.", 15, 5, 120, 1, "s");

    private final BoolSetting buttons = bool("Buttons", "Shop button under the card.", true);
    private final BoolSetting elapsed = bool("Elapsed", "Session timer.", true);
    private final BoolSetting health = bool("Health", "Append health to the user line.", false);

    /** Written and read only by the worker; null while disconnected. */
    private volatile RandomAccessFile pipe;
    private volatile String pipePath = "";
    /** Latest frame the game thread wants on Discord. */
    private volatile String want = "";
    /** Last frame the worker actually flushed. */
    private volatile String sent = "";

    private volatile boolean wanted;
    /** One "presence sent" log per connection, not per refresh. */
    private volatile boolean announced;
    private final Object lock = new Object();
    private Thread worker;
    private long startTime;
    private long lastBuild;
    private String lastSignature = "";
    private int nonce = 1;

    public DiscordRPC() {
        super("DiscordRPC", "Shows LetoWare in your Discord activity.", Category.MISC);
        settings.add(appId);
        settings.add(imageKey);
        // ModuleManager only ticks modules while a world is loaded, and the card
        // should be on the profile from the moment Discord is up. This listener
        // covers the title screen and the server list.
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (!enabled() || (client.player != null && client.world != null)) {
                return;
            }
            if (System.currentTimeMillis() - lastBuild < 5000L) {
                return;
            }
            push();
        });
    }

    // ------------------------------------------------------------------ lifecycle

    @Override
    public void onEnable() {
        startTime = System.currentTimeMillis() / 1000L;
        lastBuild = 0;
        lastSignature = "";
        want = "";
        sent = "";
        wanted = true;
        // First frame is built here so the card is on the profile before the
        // player ever joins a world - onTick only runs with a world loaded.
        push();
        startWorker();
    }

    @Override
    public void onDisable() {
        // Only flags. Closing the handle here would run on the game thread and
        // can wait behind an in-flight write; the worker closes its own pipe.
        wanted = false;
        want = "";
    }

    private void startWorker() {
        synchronized (lock) {
            if (worker != null && worker.isAlive()) {
                return;
            }
            worker = new Thread(this::pump, "LetoWare-DiscordRPC");
            worker.setDaemon(true);
            worker.start();
        }
    }

    /** The only place that touches the pipe. Never called from the game thread. */
    private void pump() {
        while (wanted) {
            try {
                if (pipe == null) {
                    connect();
                    if (pipe == null) {
                        sleep(5000);
                    }
                    continue;
                }
                String frame = want;
                if (frame != null && !frame.isEmpty() && !frame.equals(sent)) {
                    // Discord gone means the pipe name is gone; one stat is
                    // cheaper than a write into a dead handle.
                    if (!new java.io.File(pipePath).exists()) {
                        closePipe();
                        sleep(1000);
                        continue;
                    }
                    writeFrame(pipe, 1, frame);
                    sent = frame;
                    if (!announced) {
                        announced = true;
                        LetoWare.LOG.info("Discord presence sent");
                    }
                }
                sleep(50);
            } catch (IOException broken) {
                // Discord closed the pipe or quit. Retry from scratch.
                closePipe();
                sleep(1000);
            } catch (RuntimeException failure) {
                closePipe();
                sleep(1000);
            }
        }
        closePipe();
        synchronized (lock) {
            worker = null;
        }
        // Re-enabled while this worker was leaving the loop.
        if (wanted) {
            startWorker();
        }
    }

    private void connect() {
        String id = appId.get();
        if (id == null || id.isBlank()) {
            id = DEFAULT_APP_ID;
        }
        for (int index = 0; index < 10 && wanted; index++) {
            String path = "\\\\.\\pipe\\discord-ipc-" + index;
            // Never reach CreateFile for a pipe Discord has not created; the
            // stat is instant, the open on a busy pipe is not guaranteed to be.
            if (!new java.io.File(path).exists()) {
                continue;
            }
            RandomAccessFile candidate = null;
            try {
                candidate = new RandomAccessFile(path, "rw");
                writeFrame(candidate, 0, "{\"v\":1,\"client_id\":\"" + id.trim() + "\"}");
                pipePath = path;
                sent = "";
                announced = false;
                pipe = candidate;
                LetoWare.LOG.info("Discord RPC connected on {}", path);
                return;
            } catch (IOException failure) {
                closeQuietly(candidate);
            }
        }
    }

    private void writeFrame(RandomAccessFile target, int opcode, String json) throws IOException {
        byte[] body = json.getBytes(StandardCharsets.UTF_8);
        ByteBuffer buffer = ByteBuffer.allocate(8 + body.length).order(ByteOrder.LITTLE_ENDIAN);
        buffer.putInt(opcode);
        buffer.putInt(body.length);
        buffer.put(body);
        target.write(buffer.array());
    }

    private void closePipe() {
        RandomAccessFile current = pipe;
        pipe = null;
        sent = "";
        closeQuietly(current);
    }

    private void closeQuietly(RandomAccessFile target) {
        if (target == null) {
            return;
        }
        try {
            target.close();
        } catch (IOException ignored) {
        }
    }

    private void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
    }

    // ------------------------------------------------------------------ presence

    @Override
    public void onTick() {
        if (!wanted) {
            return;
        }
        String signature = signature();
        long now = System.currentTimeMillis();
        // Rebuild on any visible change, otherwise refresh on the interval so a
        // frame dropped while Discord restarted repairs itself.
        boolean changed = !signature.equals(lastSignature);
        boolean due = now - lastBuild > interval.value() * 1000L;
        if (!changed && !due) {
            return;
        }
        lastSignature = signature;
        lastBuild = now;
        push();
    }

    private void push() {
        // Config is restored from inside the MinecraftClient constructor, where
        // getInstance() is still null; nothing to show yet at that point.
        if (mc == null) {
            return;
        }
        String signature = signature();
        lastSignature = signature;
        lastBuild = System.currentTimeMillis();
        want = payload(signature);
    }

    private String signature() {
        String user = mc.getSession() == null ? "" : mc.getSession().getUsername();
        long hp = health.value() && mc.player != null ? Math.round(mc.player.getHealth()) : 0;
        return user + "|" + address() + "|" + hp;
    }

    private String payload(String signature) {
        String[] parts = signature.split("\\|", 3);
        String user = parts.length > 0 ? parts[0] : "";
        String server = parts.length > 1 ? parts[1] : "unknown";
        String hp = parts.length > 2 && !parts[2].equals("0") ? parts[2] : "";

        StringBuilder first = new StringBuilder("user: ").append(user);
        if (!hp.isEmpty()) {
            first.append("  ").append(hp).append(" hp");
        }

        StringBuilder json = new StringBuilder(256);
        json.append("{\"cmd\":\"SET_ACTIVITY\",\"nonce\":\"").append(nonce++).append("\",\"args\":{\"pid\":")
                .append(ProcessHandle.current().pid()).append(",\"activity\":{")
                // Card title. Old clients ignore the field and fall back to the
                // application name, which is why the app id setting matters.
                .append("\"name\":\"LetoWare ").append(LetoWare.VERSION).append("\",")
                .append("\"type\":0,")
                .append("\"details\":\"").append(escape(first.toString())).append("\",")
                .append("\"state\":\"").append(escape("ip: " + server)).append("\"");

        String key = imageKey.get();
        if (key != null && !key.isBlank()) {
            json.append(",\"assets\":{\"large_image\":\"").append(escape(key.trim()))
                    .append("\",\"large_text\":\"LetoWare ").append(LetoWare.VERSION).append("\"}");
        }
        if (elapsed.value()) {
            json.append(",\"timestamps\":{\"start\":").append(startTime).append("}");
        }
        if (buttons.value()) {
            json.append(",\"buttons\":[{\"label\":\"").append(escape(SHOP_LABEL))
                    .append("\",\"url\":\"").append(SHOP_URL).append("\"}]");
        }
        json.append("}}}");
        return json.toString();
    }

    private String address() {
        if (mc.getCurrentServerEntry() != null) {
            String entry = mc.getCurrentServerEntry().address;
            return entry == null || entry.isBlank() ? "unknown" : entry;
        }
        if (mc.isInSingleplayer()) {
            return "singleplayer";
        }
        return "main menu";
    }

    private String escape(String text) {
        if (text == null) {
            return "";
        }
        StringBuilder out = new StringBuilder(text.length() + 8);
        for (int i = 0; i < text.length() && out.length() < 120; i++) {
            char c = text.charAt(i);
            switch (c) {
                case '\\' -> out.append("\\\\");
                case '"' -> out.append("\\\"");
                case '\n', '\r', '\t' -> out.append(' ');
                default -> {
                    if (c >= 0x20) {
                        out.append(c);
                    }
                }
            }
        }
        return out.toString();
    }

    @Override
    public String suffix() {
        return pipe == null ? "idle" : "live";
    }
}

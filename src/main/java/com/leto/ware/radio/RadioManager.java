package com.leto.ware.radio;

import javazoom.jl.decoder.Bitstream;
import javazoom.jl.decoder.Decoder;
import javazoom.jl.decoder.Header;
import javazoom.jl.decoder.Obuffer;
import javazoom.jl.decoder.SampleBuffer;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.SourceDataLine;
import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Internet radio, decoded in-process.
 *
 * JLayer handles the MPEG frames; the icecast metadata blocks are stripped out
 * of the stream here so the decoder never sees them, and the StreamTitle is read
 * on the way past. Audio goes straight into a SourceDataLine: no OS mixer, no
 * Spotify, no Yandex - this is the client's own output and is rendered as such.
 *
 * One worker thread per playback generation. Switching station bumps the
 * generation, which makes the old worker exit at its next boundary without
 * touching the line the new one owns.
 */
public final class RadioManager {

    public record Station(String name, String genre, String url) {
    }

    /** Verified direct MP3 endpoints. 128 kbit SomaFM, 128 kbit laut.fm. */
    public static final List<Station> STATIONS = List.of(
            new Station("Groove Salad", "ambient / downtempo", "https://ice1.somafm.com/groovesalad-128-mp3"),
            new Station("Drone Zone", "ambient / drone", "https://ice1.somafm.com/dronezone-128-mp3"),
            new Station("Lush", "vocal chill", "https://ice1.somafm.com/lush-128-mp3"),
            new Station("Space Station", "space music", "https://ice1.somafm.com/spacestation-128-mp3"),
            new Station("Deep Space One", "dark ambient", "https://ice1.somafm.com/deepspaceone-128-mp3"),
            new Station("Mission Control", "nasa / ambient", "https://ice1.somafm.com/missioncontrol-128-mp3"),
            new Station("Secret Agent", "lounge / spy", "https://ice1.somafm.com/secretagent-128-mp3"),
            new Station("Indie Pop Rocks", "indie pop", "https://ice1.somafm.com/indiepop-128-mp3"),
            new Station("Underground 80s", "synth / wave", "https://ice1.somafm.com/u80s-128-mp3"),
            new Station("Boot Liquor", "americana", "https://ice1.somafm.com/bootliquor-128-mp3"),
            new Station("Folk Forward", "folk / acoustic", "https://ice1.somafm.com/folkfwd-128-mp3"),
            new Station("Beat Blender", "house / techno", "https://ice1.somafm.com/beatblender-128-mp3"),
            new Station("Fluid", "instrumental hiphop", "https://ice1.somafm.com/fluid-128-mp3"),
            new Station("The Trip", "progressive", "https://ice1.somafm.com/thetrip-128-mp3"),
            new Station("Metal Detector", "metal", "https://ice1.somafm.com/metal-128-mp3"),
            new Station("Def Con Radio", "electronic", "https://ice1.somafm.com/defcon-128-mp3"),
            new Station("Sonic Universe", "jazz", "https://ice1.somafm.com/sonicuniverse-128-mp3"),
            new Station("Left Coast 70s", "mellow rock", "https://ice1.somafm.com/seventies-128-mp3"),
            new Station("laut.fm lofi", "lo-fi hiphop", "https://stream.laut.fm/lofi"),
            new Station("laut.fm chillhop", "chillhop", "https://stream.laut.fm/chillhop"),
            new Station("laut.fm synthwave", "synthwave", "https://stream.laut.fm/synthwave"),
            new Station("laut.fm hardstyle", "hardstyle", "https://stream.laut.fm/hardstyle")
    );

    private static RadioManager instance;

    public static RadioManager get() {
        if (instance == null) {
            instance = new RadioManager();
        }
        return instance;
    }

    private final AtomicInteger generation = new AtomicInteger();

    private volatile int stationIndex;
    private volatile float volume = 0.65f;
    private volatile boolean paused;
    private volatile boolean running;
    private volatile boolean buffering;
    private volatile String track = "";
    private volatile String status = "idle";

    private volatile boolean reconnect = true;
    private volatile boolean stopOnDisconnect = true;
    private volatile int reconnectDelayMs = 2500;

    private Thread worker;
    private SourceDataLine line;

    private RadioManager() {
    }

    // ------------------------------------------------------------------ api

    public List<Station> stations() {
        return STATIONS;
    }

    public int stationIndex() {
        return stationIndex;
    }

    public Station station() {
        return STATIONS.get(Math.max(0, Math.min(STATIONS.size() - 1, stationIndex)));
    }

    public String track() {
        return track;
    }

    public String status() {
        return status;
    }

    public boolean paused() {
        return paused;
    }

    public boolean playing() {
        return running;
    }

    public boolean buffering() {
        return buffering;
    }

    public float volume() {
        return volume;
    }

    public void setVolume(float value) {
        volume = Math.max(0f, Math.min(1f, value));
    }

    public void setReconnect(boolean value) {
        reconnect = value;
    }

    public void setStopOnDisconnect(boolean value) {
        stopOnDisconnect = value;
    }

    public void setReconnectDelay(int ms) {
        reconnectDelayMs = Math.max(500, ms);
    }

    public void setPaused(boolean value) {
        paused = value;
        if (running && !value) {
            status = "playing";
        }
    }

    /** Starts (or restarts) the given station. Index is clamped. */
    public void play(int index) {
        int next = Math.max(0, Math.min(STATIONS.size() - 1, index));
        boolean changed = next != stationIndex || !running;
        stationIndex = next;
        track = "";
        paused = false;
        if (changed) {
            restart();
        }
    }

    public void play() {
        play(stationIndex);
    }

    public void stop() {
        running = false;
        generation.incrementAndGet();
        Thread current = worker;
        if (current != null) {
            current.interrupt();
        }
        closeLine();
        status = "idle";
        buffering = false;
    }

    private void restart() {
        running = true;
        paused = false;
        buffering = true;
        status = "connecting";
        int gen = generation.incrementAndGet();

        // The old worker owns a socket and a line; drop the line on this thread
        // so the new one opens a fresh device instead of racing for it.
        closeLine();
        Thread old = worker;
        if (old != null && old.isAlive()) {
            old.interrupt();
        }

        Thread thread = new Thread(() -> run(gen), "LetoWare-Radio");
        thread.setDaemon(true);
        worker = thread;
        thread.start();
    }

    // ------------------------------------------------------------------ worker

    private void run(int gen) {
        while (running && gen == generation.get()) {
            HttpURLConnection connection = null;
            try {
                Station station = station();
                status = "connecting";
                connection = (HttpURLConnection) new URL(station.url()).openConnection();
                connection.setRequestProperty("User-Agent", "LetoWare/1.0");
                connection.setRequestProperty("Icy-MetaData", "1");
                connection.setConnectTimeout(8000);
                connection.setReadTimeout(12000);
                connection.connect();

                int metaInt = parseInt(connection.getHeaderField("icy-metaint"), 0);
                InputStream stream = new BufferedInputStream(new IcyStream(connection.getInputStream(),
                        metaInt, this::acceptTitle), 32 * 1024);

                status = "playing";
                buffering = false;
                stream(stream, gen);
            } catch (Exception e) {
                if (gen != generation.get() || !running) {
                    return;
                }
                buffering = true;
                status = "reconnecting";
                if (!reconnect || stopOnDisconnect) {
                    if (stopOnDisconnect) {
                        stop();
                        status = "disconnected";
                    } else {
                        status = "error: " + e.getMessage();
                    }
                    return;
                }
                sleep(reconnectDelayMs);
            } finally {
                if (connection != null) {
                    try {
                        connection.disconnect();
                    } catch (RuntimeException ignored) {
                    }
                }
            }
        }
    }

    private void stream(InputStream input, int gen) throws Exception {
        Bitstream bitstream = new Bitstream(input);
        Decoder decoder = new Decoder();

        boolean lineOpen = false;
        try {
            while (running && gen == generation.get()) {
                Header header = bitstream.readFrame();
                if (header == null) {
                    break;
                }
                Obuffer decoded = decoder.decodeFrame(header, bitstream);
                if (!(decoded instanceof SampleBuffer buffer)) {
                    bitstream.closeFrame();
                    continue;
                }
                int length = buffer.getBufferLength();
                short[] samples = buffer.getBuffer();

                if (!lineOpen && length > 0) {
                    openLine(buffer.getSampleFrequency(), buffer.getChannelCount());
                    lineOpen = true;
                    status = "playing";
                }
                if (line != null && !paused && length > 0) {
                    write(samples, length);
                }
                buffer.clear_buffer();
                bitstream.closeFrame();
            }
            if (running && gen == generation.get()) {
                throw new IOException("stream ended");
            }
        } finally {
            try {
                bitstream.close();
            } catch (Exception ignored) {
            }
            closeLine();
        }
    }

    private void openLine(int rate, int channels) throws Exception {
        if (rate <= 0 || channels <= 0) {
            rate = 44100;
            channels = 2;
        }
        AudioFormat format = new AudioFormat(rate, 16, channels, true, false);
        DataLine.Info info = new DataLine.Info(SourceDataLine.class, format);
        SourceDataLine dataLine = (SourceDataLine) AudioSystem.getLine(info);
        dataLine.open(format, 64 * 1024);
        dataLine.start();
        line = dataLine;
    }

    private void write(short[] samples, int length) {
        SourceDataLine target = line;
        if (target == null) {
            return;
        }
        float gain = volume;
        byte[] bytes = new byte[length * 2];
        for (int i = 0; i < length; i++) {
            int value = (int) (samples[i] * gain);
            value = Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, value));
            bytes[i * 2] = (byte) value;
            bytes[i * 2 + 1] = (byte) (value >> 8);
        }
        target.write(bytes, 0, bytes.length);
    }

    private synchronized void closeLine() {
        SourceDataLine current = line;
        line = null;
        if (current != null) {
            try {
                current.stop();
                current.flush();
                current.close();
            } catch (RuntimeException ignored) {
            }
        }
    }

    private void acceptTitle(String raw) {
        String title = raw;
        int start = title.indexOf("StreamTitle='");
        if (start >= 0) {
            int end = title.indexOf("';", start);
            title = end > start ? title.substring(start + 13, end) : title.substring(start + 13);
        } else {
            return;
        }
        title = title.trim();
        if (!title.isEmpty()) {
            track = title;
        }
    }

    private static int parseInt(String value, int fallback) {
        if (value == null) {
            return fallback;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** Icecast metadata stripping. When metaint is 0 it is a plain byte stream. */
    private static final class IcyStream extends InputStream {

        private final InputStream inner;
        private final int metaint;
        private final java.util.function.Consumer<String> onMetadata;

        private int audioLeft;
        private int metaLeft;
        private byte[] meta = new byte[0];
        private int metaFill;

        IcyStream(InputStream inner, int metaint, java.util.function.Consumer<String> onMetadata) {
            this.inner = inner;
            this.metaint = metaint;
            this.audioLeft = metaint;
            this.onMetadata = onMetadata;
        }

        @Override
        public int read() throws IOException {
            if (metaint <= 0) {
                return inner.read();
            }
            while (true) {
                if (metaLeft > 0) {
                    int b = inner.read();
                    if (b < 0) {
                        return -1;
                    }
                    if (metaFill < meta.length) {
                        meta[metaFill++] = (byte) b;
                    }
                    metaLeft--;
                    if (metaLeft == 0) {
                        emit();
                    }
                    continue;
                }
                if (audioLeft == 0) {
                    int length = inner.read();
                    if (length < 0) {
                        return -1;
                    }
                    metaLeft = length * 16;
                    if (metaLeft == 0) {
                        audioLeft = metaint;
                        continue;
                    }
                    meta = new byte[metaLeft];
                    metaFill = 0;
                    continue;
                }
                int b = inner.read();
                if (b < 0) {
                    return -1;
                }
                audioLeft--;
                return b;
            }
        }

        private void emit() {
            if (metaFill > 0 && onMetadata != null) {
                String text = new String(meta, 0, metaFill, StandardCharsets.ISO_8859_1)
                        .replace("\u0000", "");
                onMetadata.accept(text);
            }
            meta = new byte[0];
            metaFill = 0;
            audioLeft = metaint;
        }

        @Override
        public int read(byte[] buffer, int offset, int length) throws IOException {
            if (length == 0) {
                return 0;
            }
            // Byte-wise on purpose: the metadata boundary can land anywhere, and
            // a buffered read that crosses it would hand audio to the decoder
            // with a text block glued in the middle.
            int first = read();
            if (first < 0) {
                return -1;
            }
            buffer[offset] = (byte) first;
            int count = 1;
            while (count < length) {
                int next = read();
                if (next < 0) {
                    break;
                }
                buffer[offset + count] = (byte) next;
                count++;
            }
            return count;
        }

        @Override
        public void close() throws IOException {
            inner.close();
        }
    }
}

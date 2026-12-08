package com.leto.ware.modules.misc;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.radio.RadioManager;
import com.leto.ware.setting.BoolSetting;
import com.leto.ware.setting.NumberSetting;

/**
 * Radio transport. Enabling starts the station stored in the config; disabling
 * closes the stream. The station list itself lives in the ClickGUI Radio tab -
 * this module owns the transport and the limits so every part of playback is
 * both configurable and bindable.
 */
public class Radio extends Module {

    private final NumberSetting station = number("Station", "Station index in the radio tab.", 1, 1,
            RadioManager.STATIONS.size(), 1);
    private final NumberSetting volume = number("Volume", "Playback volume.", 65, 0, 100, 1, "%");
    private final NumberSetting reconnectDelay = number("Reconnect delay", "Milliseconds between retries.",
            2500, 500, 15000, 250, "ms");

    private final BoolSetting pause = bool("Pause", "Hold playback without dropping the station.", false);
    private final BoolSetting reconnect = bool("Reconnect", "Retry after a stream drops.", true);
    private final BoolSetting stopOnDisconnect = bool("Stop on disconnect", "Stop instead of retrying forever.", true);

    // Last station this module actually started. Comparing against this instead
    // of the manager's index is what makes the Station slider re-tune while the
    // stream is already running, and it also stops the tick from resurrecting a
    // stream that stopOnDisconnect deliberately killed.
    private int lastStation = -1;

    public Radio() {
        super("Radio", "In-client internet radio.", Category.MISC);
    }

    @Override
    public void onEnable() {
        RadioManager radio = RadioManager.get();
        radio.setVolume(volume.floatValue() / 100f);
        radio.setReconnect(reconnect.value());
        radio.setStopOnDisconnect(stopOnDisconnect.value());
        radio.setReconnectDelay(reconnectDelay.intValue());
        radio.setPaused(pause.value());
        lastStation = station.intValue() - 1;
        radio.play(lastStation);
    }

    @Override
    public void onTick() {
        RadioManager radio = RadioManager.get();
        radio.setVolume(volume.floatValue() / 100f);
        radio.setReconnect(reconnect.value());
        radio.setStopOnDisconnect(stopOnDisconnect.value());
        radio.setReconnectDelay(reconnectDelay.intValue());
        radio.setPaused(pause.value());

        int selected = station.intValue() - 1;
        if (selected != lastStation) {
            lastStation = selected;
            radio.play(selected);
        }
    }

    @Override
    public void onDisable() {
        RadioManager.get().stop();
    }

    /** Called by the ClickGUI station list so both views agree. */
    public void tune(int index) {
        int clamped = Math.max(0, Math.min(RadioManager.STATIONS.size() - 1, index));
        station.set((double) clamped + 1);
        lastStation = clamped;
        RadioManager.get().play(clamped);
        if (!enabled()) {
            setEnabled(true);
        }
    }

    public int stationIndex() {
        return station.intValue() - 1;
    }

    public boolean pausedSetting() {
        return pause.value();
    }

    public void setVolumePercent(int percent) {
        int clamped = Math.max(0, Math.min(100, percent));
        volume.set((double) clamped);
        RadioManager.get().setVolume(clamped / 100f);
    }

    public void togglePause() {
        boolean next = !pause.value();
        pause.set(next);
        RadioManager.get().setPaused(next);
    }

    @Override
    public String suffix() {
        RadioManager radio = RadioManager.get();
        return radio.playing() ? radio.station().name() : "";
    }
}

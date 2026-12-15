package com.leto.ware.modules.misc;

import com.leto.ware.module.Category;
import com.leto.ware.module.Module;
import com.leto.ware.setting.StringSetting;

/**
 * Fills a sign the moment the edit screen opens.
 *
 * <p>The text is a single setting with {@code \n} or {@code |} between lines.
 * Each line is clipped to the sign's own 15-character limit, because a longer
 * string is rejected by the server and shows as a truncated edit on the client
 * that does not match what the block holds.
 *
 * <p>The actual write happens in {@code AbstractSignEditScreenMixin}: the screen
 * owns a private messages array, and both the live preview and the update packet
 * are built from it, so the module only supplies the lines.
 */
public class AutoSign extends Module {

    private final StringSetting text = string("Text", "Sign lines, separated by \\n or |.", "LetoWare|2.0.2");

    public AutoSign() {
        super("AutoSign", "Writes sign text automatically.", Category.MISC);
    }

    public StringSetting textSetting() {
        return text;
    }

    /**
     * Writes the configured lines into a sign message array.
     *
     * @return true when at least one line was written
     */
    public boolean fill(String[] messages) {
        if (messages == null || messages.length == 0) {
            return false;
        }
        String raw = text.get();
        if (raw == null || raw.isBlank()) {
            return false;
        }
        String[] lines = raw.replace("\\n", "\n").split("[\\n|]", -1);
        int written = 0;
        for (int i = 0; i < messages.length && i < lines.length; i++) {
            String line = lines[i].trim();
            if (line.length() > 15) {
                line = line.substring(0, 15);
            }
            messages[i] = line;
            if (!line.isEmpty()) {
                written++;
            }
        }
        return written > 0;
    }
}

package yousef.fpshud;

import java.util.regex.Pattern;
import org.geysermc.geyser.session.GeyserSession;
import yousef.hudshare.HudShare;

/** Puts one player's FPS line in the message all HUD mods share. Only touched on the player's Geyser thread. */
final class Channel {
    private static final Pattern TOKEN = Pattern.compile("[A-Z][0-9]?");

    final GeyserSession session;
    private String last = "";
    private String tokens = "";

    Channel(GeyserSession session) {
        this.session = session;
    }

    /** 'L' or 'R' for the side the minimap is on, or 0 if it's off or not there. */
    char minimapSide() {
        String map = HudShare.raw(session, "minimap");
        return map.startsWith("m1") && map.length() > 6 ? map.charAt(6) : 0;
    }

    /** Every tick, with what to show. */
    void tick(String text) {
        if (!text.equals(last)) {
            last = text;
            tokens = text.startsWith(FpsLog.NOTHING) ? "" : TOKEN.matcher(text).replaceAll("w$0");
        }
        HudShare.small(session, "fpshud", text, tokens, "");
    }
}

package io.github.creepyghast.stkquiet;

/** Pure policy, deliberately independent of Android for local tests. */
final class Policy {
    static final String GROUP = "quiet_v1";
    static final String ENABLE = "enabled", TEXT = "text", ALL_TEXT = "all_text",
        VIBRATE = "vibrate", SOUND = "sound", ALL_TONE = "all_tone", FLASH = "flash", DEBUG = "debug";
    final boolean enabled, text, allText, vibrate, sound, allTone, flash, debug;
    Policy(boolean enabled, boolean text, boolean allText, boolean vibrate, boolean sound,
           boolean allTone, boolean flash, boolean debug) {
        this.enabled=enabled; this.text=text; this.allText=allText; this.vibrate=vibrate;
        this.sound=sound; this.allTone=allTone; this.flash=flash; this.debug=debug;
    }
    static Policy defaults() { return new Policy(true,true,false,true,true,false,false,false); }
    static Policy off() { return new Policy(false,false,false,false,false,false,false,false); }
    boolean blockText(String s) {
        if (!enabled || !text || s == null || s.isEmpty()) return false;
        return allText || (s.contains("中国移动") && s.contains("话费账单") && s.contains("查询"));
    }
    boolean quietTone(boolean dialog) { return enabled && (!dialog || allTone) && (vibrate || sound); }
    boolean blockFlash(String pkg, String cls, boolean pdu) {
        return enabled && flash && pdu && "com.android.mms".equals(pkg)
                && "com.android.mms.ui.ClassZeroActivity".equals(cls);
    }
}

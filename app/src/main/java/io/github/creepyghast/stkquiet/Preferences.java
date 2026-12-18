package io.github.creepyghast.stkquiet;
import android.content.SharedPreferences;
final class Preferences {
    static Policy read(SharedPreferences p) {
        Policy d=Policy.defaults();
        return new Policy(p.getBoolean(Policy.ENABLE,d.enabled),p.getBoolean(Policy.TEXT,d.text),
            p.getBoolean(Policy.ALL_TEXT,d.allText),p.getBoolean(Policy.VIBRATE,d.vibrate),
            p.getBoolean(Policy.SOUND,d.sound),p.getBoolean(Policy.ALL_TONE,d.allTone),
            p.getBoolean(Policy.FLASH,d.flash),p.getBoolean(Policy.DEBUG,d.debug));
    }
}

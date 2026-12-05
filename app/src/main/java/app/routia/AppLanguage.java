package app.routia;
import android.app.LocaleManager;
import android.content.Context;
import android.os.Build;
import android.os.LocaleList;
import java.util.Locale;
/**
 * The app has no language setting of its own: it shows Japanese or English following the device language
 * (Japanese when the device's language is Japanese, English otherwise). This class refreshes the text that lives
 * outside an open screen (widgets, notification channels) when the device language changes, and offers a test pin.
 */
public final class AppLanguage {
    static final String PREFS="routia_language",APPLIED="applied_tag";
    private static volatile String pinned;
    private AppLanguage(){}
    /** Test hook: force "ja" or "en" for the whole process (null releases it). Instrumentation suites pin "ja" so Japanese assertions hold on any emulator language. */
    public static void pinForTests(String value){pinned="ja".equals(value)||"en".equals(value)?value:null;S.reset();}
    static String pinned(){return pinned;}
    /** Builds that offered a language choice (not released) may have left a per-app language override: clear it so the app follows the device. */
    static void followDevice(Context c){
        if(Build.VERSION.SDK_INT<33||pinned!=null)return;
        try{LocaleManager manager=c.getSystemService(LocaleManager.class);if(manager!=null&&!manager.getApplicationLocales().isEmpty())manager.setApplicationLocales(LocaleList.getEmptyLocaleList());}catch(RuntimeException ignored){}
    }
    /** Refresh everything that shows text outside an open screen: widgets and notification channels. */
    static void onLanguageChanged(Context c){
        Locale now=S.locale();c.getSharedPreferences(PREFS,Context.MODE_PRIVATE).edit().putString(APPLIED,now.toLanguageTag()).apply();
        try{HabitWidget.update(c);ProgressWidget.update(c);}catch(RuntimeException ignored){}
        try{Reminders.channels(c);ReportNotices.channel(c);FocusReceiver.channel(c);}catch(RuntimeException ignored){}
    }
    /** Called at process start and on configuration changes: update outside text if the language moved since last time. */
    static void syncIfChanged(Context c){
        String now=S.locale().toLanguageTag();
        if(!now.equals(c.getSharedPreferences(PREFS,Context.MODE_PRIVATE).getString(APPLIED,null)))onLanguageChanged(c);
    }
}

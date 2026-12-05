package app.routia;
import android.app.Activity;
import android.app.LocaleManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.os.Build;
import android.os.LocaleList;
import java.util.Locale;
/**
 * In-app language choice: follow the device (default), Japanese or English.
 * Android 13+ keeps the choice in the system per-app language setting (shared with Settings);
 * Android 8-12 keep it in a private preference and wrap each Context.
 */
public final class AppLanguage {
    public static final String SYSTEM="system",JAPANESE="ja",ENGLISH="en";
    static final String PREFS="routia_language",KEY="choice",APPLIED="applied_tag";
    private static volatile String pinned;
    private AppLanguage(){}
    /** Test hook: force a language for the whole process (null releases it). Instrumentation suites pin "ja" so Japanese assertions hold on any emulator language. */
    public static void pinForTests(String value){pinned=value==null?null:normalize(value);S.reset();}
    static boolean pinned(){return pinned!=null;}
    public static String[] choices(){return new String[]{SYSTEM,JAPANESE,ENGLISH};}
    static String normalize(String value){return JAPANESE.equals(value)||ENGLISH.equals(value)?value:SYSTEM;}
    static SharedPreferences prefs(Context c){return c.getSharedPreferences(PREFS,Context.MODE_PRIVATE);}
    /** Current choice as one of SYSTEM, JAPANESE, ENGLISH. */
    public static String choice(Context c){
        if(pinned!=null)return pinned;
        if(Build.VERSION.SDK_INT>=33){
            LocaleManager manager=c.getSystemService(LocaleManager.class);
            if(manager!=null){LocaleList list=manager.getApplicationLocales();return list.isEmpty()?SYSTEM:normalize(list.get(0).getLanguage());}
        }
        return normalize(prefs(c).getString(KEY,SYSTEM));
    }
    /** Wrap a base Context so framework strings (dialogs, pickers) follow the chosen language on Android 8-12. */
    public static Context wrap(Context base){
        if(Build.VERSION.SDK_INT>=33&&pinned==null)return base;
        String choice=choice(base);if(SYSTEM.equals(choice))return base;
        Configuration c=new Configuration(base.getResources().getConfiguration());Locale l=Locale.forLanguageTag(choice);c.setLocale(l);c.setLayoutDirection(l);
        return base.createConfigurationContext(c);
    }
    /** Save a new choice; the caller recreates its screen on Android 12 and lower. */
    public static void set(Activity activity,String value){
        String choice=normalize(value);if(choice.equals(choice(activity)))return;
        if(Build.VERSION.SDK_INT>=33){
            LocaleManager manager=activity.getSystemService(LocaleManager.class);
            manager.setApplicationLocales(SYSTEM.equals(choice)?LocaleList.getEmptyLocaleList():LocaleList.forLanguageTags(choice));
        }else{
            prefs(activity).edit().putString(KEY,choice).commit();
        }
        S.reset();onLanguageChanged(activity.getApplicationContext());
        if(Build.VERSION.SDK_INT<33)activity.recreate();
    }
    /** Localized label of a choice, always in its own language except "follow device". */
    public static String label(String choice){return JAPANESE.equals(choice)?"日本語":ENGLISH.equals(choice)?"English":S.s(R.string.language_system);}
    /** Refresh everything that shows text outside an open screen: widgets and notification channels. */
    static void onLanguageChanged(Context c){
        Locale now=S.locale();prefs(c).edit().putString(APPLIED,now.toLanguageTag()).apply();
        try{HabitWidget.update(c);ProgressWidget.update(c);}catch(RuntimeException ignored){}
        try{Reminders.channels(c);ReportNotices.channel(c);FocusReceiver.channel(c);}catch(RuntimeException ignored){}
    }
    /** Called at process start and on configuration changes: update outside text if the language moved since last time. */
    static void syncIfChanged(Context c){
        String now=S.locale().toLanguageTag();
        if(!now.equals(prefs(c).getString(APPLIED,null)))onLanguageChanged(c);
    }
}

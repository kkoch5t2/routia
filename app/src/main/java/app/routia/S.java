package app.routia;
import android.content.Context;
import android.content.res.Configuration;
import android.content.res.Resources;
import java.util.Locale;
/** Context-free access to strings in the language chosen in the app (or the device language). */
public final class S {
    private static Context app;private static Resources cached;private static String cachedFor;
    private S(){}
    static synchronized void init(Context context){
        Context base=context.getApplicationContext()==null?context:context.getApplicationContext();app=base;cached=null;cachedFor=null;
        Msg.install(key->{Resources r=resources();int id=r.getIdentifier(key,"string",app.getPackageName());return id==0?null:r.getString(id);});
    }
    static synchronized void reset(){cached=null;cachedFor=null;}
    static synchronized Resources resources(){
        if(app==null)throw new IllegalStateException("S.init has not run");
        // Android 13+ applies the per-app language to the whole app, so the application resources are already right.
        if(android.os.Build.VERSION.SDK_INT>=33&&!AppLanguage.pinned())return app.getResources();
        if(cached==null){
            String choice=AppLanguage.choice(app);
            if(AppLanguage.SYSTEM.equals(choice))cached=app.getResources();
            else{Configuration c=new Configuration(app.getResources().getConfiguration());c.setLocale(Locale.forLanguageTag(choice));cached=app.createConfigurationContext(c).getResources();}
            cachedFor=choice;
        }
        // Following the device: the application resources track system language changes by themselves.
        return AppLanguage.SYSTEM.equals(cachedFor)?app.getResources():cached;
    }
    public static String s(int id){return resources().getString(id);}
    public static String p(int id,long count,Object... args){return resources().getQuantityString(id,(int)Math.min(count,Integer.MAX_VALUE),args);}
    public static String f(int id,Object... args){return resources().getString(id,args);}
    public static Locale locale(){
        Resources r=resources();Locale shown=Locale.forLanguageTag(r.getString(R.string.locale_tag)),device=r.getConfiguration().getLocales().get(0);
        // Keep regional formats when the device language is the displayed one; a device in another language shows English text with English dates.
        return device.getLanguage().equals(shown.getLanguage())?device:shown;
    }
    /** True when the displayed language is Japanese (used for the few layout choices that depend on it). */
    public static boolean japanese(){return "ja".equals(locale().getLanguage());}
}

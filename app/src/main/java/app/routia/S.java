package app.routia;
import android.content.Context;
import android.content.res.Configuration;
import android.content.res.Resources;
import java.util.Locale;
/** Context-free access to strings following the device language (Japanese or English). */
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
        String pin=AppLanguage.pinned();
        // Normally the application resources already follow the device language, including later changes.
        if(pin==null)return app.getResources();
        if(cached==null||!pin.equals(cachedFor)){
            Configuration c=new Configuration(app.getResources().getConfiguration());c.setLocale(Locale.forLanguageTag(pin));
            cached=app.createConfigurationContext(c).getResources();cachedFor=pin;
        }
        return cached;
    }
    public static String s(int id){return resources().getString(id);}
    public static String p(int id,long count,Object... args){return resources().getQuantityString(id,(int)Math.min(count,Integer.MAX_VALUE),args);}
    public static String f(int id,Object... args){return resources().getString(id,args);}
    /** Locale for dates and numbers: the device locale when its language is the displayed one (keeps regional formats), else the displayed language (e.g. a French device shows English text and English dates). */
    public static Locale locale(){
        Resources r=resources();Locale shown=Locale.forLanguageTag(r.getString(R.string.locale_tag)),device=r.getConfiguration().getLocales().get(0);
        return device.getLanguage().equals(shown.getLanguage())?device:shown;
    }
    /** True when the displayed language is Japanese (used for the few layout choices that depend on it). */
    public static boolean japanese(){return "ja".equals(locale().getLanguage());}
}

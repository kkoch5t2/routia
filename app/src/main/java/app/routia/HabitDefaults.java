package app.routia;
/** Optional setup fields use visible, general defaults; explicit user wording is preserved. */
public final class HabitDefaults {
    public static String defaultTitle(){return Msg.t("habit_defaults_title","今日の習慣");}
    public static String defaultMinimum(){return Msg.t("habit_defaults_minimum","少しでも取り組む");}
    public static String defaultFull(){return Msg.t("habit_defaults_full","今日の目標に取り組む");}
    public static String defaultExtra(){return Msg.t("habit_defaults_extra","目標を超えて取り組む");}
    private static String value(String input,String fallback){String text=Inputs.clean(input==null?"":input);return text.isEmpty()?fallback:text;}
    public static String title(String input){return value(input,defaultTitle());}
    public static String minimum(String input){return value(input,defaultMinimum());}
    public static String full(String input){return value(input,defaultFull());}
    public static String extra(String input){return value(input,defaultExtra());}
    /** Stored units stay language-independent: "分" for time and "回" for the default count unit; the UI localizes them for display. */
    public static String unit(String kind,String input){if("time".equals(kind))return "分";if(!"count".equals(kind))return "";String v=value(input,"回");return "times".equalsIgnoreCase(v)?"回":v;}
    private HabitDefaults(){}
}

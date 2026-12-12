package app.routia;
import android.app.*;
import android.content.*;
import android.os.*;
import android.provider.Settings;
import java.time.*;
@android.annotation.SuppressLint("ApplySharedPref") // Session boundaries must be durable before returning to another component.
public final class Focus {
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("focus",Context.MODE_PRIVATE);}
    static int boot(Context c){return Settings.Global.getInt(c.getContentResolver(),Settings.Global.BOOT_COUNT,-1);}
    private static boolean live(Context c){return prefs(c).getLong("session",0)>0;}
    /** True while a session exists. A session paused on an earlier day is discarded first, so it is never offered again. */
    static boolean exists(Context c){if(!live(c))return false;expire(c);return live(c);}
    static boolean sameBoot(Context c){return prefs(c).getInt("boot",-2)==boot(c);}
    /** Stopwatch sessions count the elapsed time up; everything else (including sessions saved by older versions) counts down. */
    static boolean stopwatch(Context c){return stopwatch(prefs(c));}
    private static boolean stopwatch(SharedPreferences p){return FocusRules.STOPWATCH.equals(FocusRules.mode(p.getString("mode",null)));}
    static synchronized boolean paused(Context c){reconcile(c);return prefs(c).getBoolean("paused",false);}
    static synchronized void reconcile(Context c){
        SharedPreferences p=prefs(c);
        if(live(c)&&!sameBoot(c)){
            SharedPreferences.Editor e=p.edit().putBoolean("paused",true).putInt("boot",boot(c));
            // A reboot pauses the session as of its last checkpoint; remember the day that checkpoint was taken on.
            if(!p.getBoolean("paused",false))e.putString("pausedDay",p.getString("seen",LocalDate.now().toString()));
            if(!stopwatch(p))e.putLong("left",p.getLong("left",p.getInt("minutes",0)*60000L));
            e.commit();c.getSystemService(AlarmManager.class).cancel(alarm(c));
        }
    }
    /** Remaining countdown time. A stopwatch has no end, so it never has time remaining. */
    static synchronized long remaining(Context c){reconcile(c);SharedPreferences p=prefs(c);if(stopwatch(p))return 0;return p.getBoolean("paused",false)?p.getLong("left",0):Math.max(0,p.getLong("end",0)-SystemClock.elapsedRealtime());}
    private static long rawElapsed(SharedPreferences p,long now){
        boolean paused=p.getBoolean("paused",false);
        if(stopwatch(p))return FocusRules.stopwatchElapsed(paused,p.getLong("elapsed",0),p.getLong("since",0),now);
        long left=paused?p.getLong("left",0):Math.max(0,p.getLong("end",0)-now);
        return FocusRules.countdownElapsed(p.getInt("minutes",0),left);
    }
    /** Elapsed milliseconds of either kind of session. */
    static synchronized long elapsed(Context c){reconcile(c);return rawElapsed(prefs(c),SystemClock.elapsedRealtime());}
    /** True once a countdown has run out. A stopwatch is never done until the user finishes it. */
    static boolean done(Context c){return !stopwatch(c)&&remaining(c)==0;}
    static synchronized void checkpoint(Context c){
        if(!exists(c)||paused(c))return;
        SharedPreferences p=prefs(c);long now=SystemClock.elapsedRealtime();
        SharedPreferences.Editor e=p.edit().putString("seen",LocalDate.now().toString());
        if(stopwatch(p))e.putLong("elapsed",rawElapsed(p,now)).putLong("since",now);else e.putLong("left",remaining(c));
        e.commit();
    }
    static synchronized void pause(Context c){
        if(!exists(c)||prefs(c).getBoolean("finished",false)||paused(c))return;
        SharedPreferences p=prefs(c);SharedPreferences.Editor e=p.edit().putBoolean("paused",true).putString("pausedDay",LocalDate.now().toString());
        if(stopwatch(p))e.putLong("elapsed",rawElapsed(p,SystemClock.elapsedRealtime()));else e.putLong("left",remaining(c));
        e.commit();c.getSystemService(AlarmManager.class).cancel(alarm(c));
    }
    static synchronized void resume(Context c){
        if(!exists(c)||!paused(c))return;
        SharedPreferences p=prefs(c);long now=SystemClock.elapsedRealtime();
        SharedPreferences.Editor e=p.edit().putBoolean("paused",false).putInt("boot",boot(c)).putString("seen",LocalDate.now().toString()).remove("pausedDay");
        if(stopwatch(p)){e.putLong("since",now).commit();return;}
        long left=remaining(c);e.putLong("end",now+left).commit();schedule(c,now+left);
    }
    /** Whether the running session pins the screen. A session without the choice (older version) pins, as before. */
    static boolean pinned(Context c){SharedPreferences p=prefs(c);return FocusRules.pinned(p.contains("pin")?p.getBoolean("pin",true):null);}
    private static SharedPreferences options(Context c){return c.getSharedPreferences("focus_options",Context.MODE_PRIVATE);}
    /** The last choice made in the start dialog. It is kept apart from the session, which is wiped when a timer ends. Default: pin. */
    static boolean pinDefault(Context c){return options(c).getBoolean("pin",true);}
    static void start(Context c,long habit,int minutes){start(c,habit,minutes,true);}
    static void start(Context c,long habit,int minutes,boolean pin){
        if(!Store.get(c).metric(habit).kind().equals("time"))throw new IllegalArgumentException(S.s(R.string.focus_001));
        if(minutes<1||minutes>FocusRules.MAX_COUNTDOWN_MINUTES)throw new IllegalArgumentException(S.s(R.string.focus_002));
        if(exists(c))throw new IllegalArgumentException(S.s(R.string.focus_003));
        long session=Store.get(c).newSession(habit),now=SystemClock.elapsedRealtime();
        prefs(c).edit().putLong("session",session).putString("mode",FocusRules.COUNTDOWN).putLong("habit",habit).putLong("start",now).putLong("end",now+minutes*60000L).putLong("left",minutes*60000L).putBoolean("paused",false).putInt("minutes",minutes).putInt("boot",boot(c)).putString("day",LocalDate.now().toString()).putString("seen",LocalDate.now().toString()).putBoolean("finished",false).putBoolean("pin",pin).commit();options(c).edit().putBoolean("pin",pin).apply();
        schedule(c,now+minutes*60000L);
    }
    /** Starts an open-ended stopwatch: no alarm, no set length. The user finishes it and the elapsed time is recorded. */
    static void startStopwatch(Context c,long habit){startStopwatch(c,habit,true);}
    static void startStopwatch(Context c,long habit,boolean pin){
        if(!Store.get(c).metric(habit).kind().equals("time"))throw new IllegalArgumentException(S.s(R.string.focus_001));
        if(exists(c))throw new IllegalArgumentException(S.s(R.string.focus_003));
        long session=Store.get(c).newSession(habit),now=SystemClock.elapsedRealtime();
        prefs(c).edit().putLong("session",session).putString("mode",FocusRules.STOPWATCH).putLong("habit",habit).putLong("start",now).putLong("elapsed",0).putLong("since",now).putBoolean("paused",false).putInt("minutes",0).putInt("boot",boot(c)).putString("day",LocalDate.now().toString()).putString("seen",LocalDate.now().toString()).putBoolean("finished",false).putBoolean("pin",pin).commit();options(c).edit().putBoolean("pin",pin).apply();
    }
    private static void schedule(Context c,long end){
        AlarmManager am=c.getSystemService(AlarmManager.class);
        try{if(Reminders.exact(c))am.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP,end,alarm(c));else am.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP,end,alarm(c));}catch(SecurityException e){am.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP,end,alarm(c));}
    }
    static PendingIntent alarm(Context c){return PendingIntent.getBroadcast(c,90,new Intent(c,FocusReceiver.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);}
    /** Idempotent: a receiver and the visible timer may finish simultaneously. Only a countdown that has run out completes here. */
    static synchronized boolean complete(Context c){
        SharedPreferences p=prefs(c);if(!exists(c)||stopwatch(p)||paused(c)||remaining(c)>0||p.getBoolean("finished",false))return false;
        return credit(c,p,p.getInt("minutes",0)*60);
    }
    /**
     * Finish a stopwatch and add its elapsed time to the habit's recorded minutes, exactly as a completed countdown does.
     * Returns false, recording nothing, when there is nothing to record (under one second) or it was already finished.
     */
    static synchronized boolean finishStopwatch(Context c){
        SharedPreferences p=prefs(c);if(!exists(c)||!stopwatch(p)||p.getBoolean("finished",false))return false;
        int seconds=FocusRules.creditedSeconds(elapsed(c));if(seconds<=0)return false;
        return credit(c,p,seconds);
    }
    private static boolean credit(Context c,SharedPreferences p,int seconds){
        long id=p.getLong("habit",-1);Store s=Store.get(c);boolean sameDay=LocalDate.now().toString().equals(p.getString("day",""));
        Store.Entry before=sameDay?s.entry(id,LocalDate.now()):null;
        boolean added=s.completeTimedSession(p.getLong("session",0),seconds);
        if(added&&sameDay&&s.habit(id)!=null){
            Store.Entry after=s.entry(id,LocalDate.now());
            p.edit().putBoolean("celebrate",Rules.shouldCelebrate("time",s.metric(id).target(),before.level(),before.amount(),after.level(),after.amount())).commit();
        }
        p.edit().putBoolean("finished",true).commit();HabitWidget.update(c);Reminders.refreshVisible(c);return added;
    }
    /**
     * Discard a paused session once its pause day is over (midnight). Nothing is added to any record; the session is kept
     * only as an interrupted, uncredited entry. A running session, and one paused today, are left alone.
     * Safe to call from any component and any number of times.
     */
    static synchronized boolean expire(Context c){
        if(!live(c))return false;
        reconcile(c);SharedPreferences p=prefs(c);
        switch(FocusRules.expiry(p.getBoolean("paused",false),p.getString("pausedDay",null),LocalDate.now())){
            case DISCARD:clear(c,true);return true;
            case STAMP:p.edit().putString("pausedDay",LocalDate.now().toString()).commit();return false;
            default:return false;
        }
    }
    static synchronized void clear(Context c,boolean abort){
        SharedPreferences p=prefs(c);
        if(abort&&live(c)){reconcile(c);int seconds=(int)Math.max(0,rawElapsed(p,SystemClock.elapsedRealtime())/1000);Store.get(c).finishSession(p.getLong("session",0),seconds,false);}
        c.getSystemService(AlarmManager.class).cancel(alarm(c));p.edit().clear().commit();c.getSystemService(NotificationManager.class).cancel("focus",2);
    }
    private Focus(){}
}

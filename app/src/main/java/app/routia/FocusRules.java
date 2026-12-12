package app.routia;
import java.time.LocalDate;
/** Pure timer rules (no Android types) shared by {@link Focus} and the domain tests. */
public final class FocusRules {
    /** Counts down a set number of minutes and records them on completion. */
    public static final String COUNTDOWN="down";
    /** Counts the elapsed time until the user finishes it. */
    public static final String STOPWATCH="up";
    public static final int MAX_COUNTDOWN_MINUTES=180;
    /** A forgotten stopwatch can never record more than a day. */
    public static final int MAX_STOPWATCH_SECONDS=24*60*60;
    public enum Expiry {KEEP,DISCARD,STAMP}
    private FocusRules(){}
    /** Sessions saved before the stopwatch existed have no mode and are countdowns. */
    public static String mode(String stored){return STOPWATCH.equals(stored)?STOPWATCH:COUNTDOWN;}
    /**
     * A paused timer survives only until the end of the day it was paused on.
     * A paused session without a readable pause day (saved by an older version) is stamped
     * with today and discarded tomorrow, never discarded on a guess.
     * A clock set backwards never discards anything.
     */
    public static Expiry expiry(boolean paused,String pausedDay,LocalDate today){
        if(!paused)return Expiry.KEEP;
        LocalDate day;
        try{day=LocalDate.parse(pausedDay);}catch(RuntimeException unreadable){return Expiry.STAMP;}
        return today.isAfter(day)?Expiry.DISCARD:Expiry.KEEP;
    }
    /** Whether the session asks Android to pin the screen. Sessions saved before the choice existed (no value) keep pinning. */
    public static boolean pinned(Boolean stored){return stored==null||stored;}
    /** Elapsed milliseconds of a stopwatch: the saved total, plus the running stretch since {@code since}. */
    public static long stopwatchElapsed(boolean paused,long saved,long since,long now){
        long base=Math.max(0,saved);
        return paused?base:base+Math.max(0,now-since);
    }
    /** Whole seconds to record, clamped to {@link #MAX_STOPWATCH_SECONDS}. Under one second records nothing. */
    public static int creditedSeconds(long elapsedMillis){
        return (int)Math.min(MAX_STOPWATCH_SECONDS,Math.max(0,elapsedMillis/1000));
    }
    /** Elapsed milliseconds of a countdown that has {@code remaining} left of {@code minutes}. */
    public static long countdownElapsed(int minutes,long remaining){
        long total=minutes*60000L;
        return Math.max(0,Math.min(total,total-remaining));
    }
    /** H:MM:SS from one hour, otherwise MM:SS, for the stopwatch clock. */
    public static String clock(long seconds){
        long s=Math.max(0,seconds);
        return s>=3600?String.format(java.util.Locale.ROOT,"%d:%02d:%02d",s/3600,s/60%60,s%60):String.format(java.util.Locale.ROOT,"%02d:%02d",s/60,s%60);
    }
}

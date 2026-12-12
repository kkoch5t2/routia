import app.routia.FocusRules;
import java.time.LocalDate;

/** Stopwatch arithmetic and the midnight discard of a paused timer. */
public class FocusRulesTest {
    static int n;
    static void check(boolean ok,String message){n++;if(!ok)throw new AssertionError(message);}
    public static void main(String[] args){
        LocalDate today=LocalDate.of(2026,12,9);
        // Mode: only an explicit stopwatch is one; legacy sessions without a mode stay countdowns.
        check(FocusRules.mode(null).equals(FocusRules.COUNTDOWN),"Legacy session is a countdown");
        check(FocusRules.mode("").equals(FocusRules.COUNTDOWN)&&FocusRules.mode("down").equals(FocusRules.COUNTDOWN),"Countdown mode");
        check(FocusRules.mode("up").equals(FocusRules.STOPWATCH),"Stopwatch mode");
        check(FocusRules.mode("anything").equals(FocusRules.COUNTDOWN),"Unknown mode falls back to countdown");

        // A paused timer lives until the end of the day it was paused on.
        check(FocusRules.expiry(false,today.minusDays(3).toString(),today)==FocusRules.Expiry.KEEP,"A running timer is never discarded");
        check(FocusRules.expiry(true,today.toString(),today)==FocusRules.Expiry.KEEP,"Paused today stays today");
        check(FocusRules.expiry(true,today.minusDays(1).toString(),today)==FocusRules.Expiry.DISCARD,"Paused yesterday is discarded at midnight");
        check(FocusRules.expiry(true,today.minusDays(40).toString(),today)==FocusRules.Expiry.DISCARD,"Long-forgotten pause is discarded");
        check(FocusRules.expiry(true,today.plusDays(1).toString(),today)==FocusRules.Expiry.KEEP,"A clock set backwards discards nothing");
        check(FocusRules.expiry(true,null,today)==FocusRules.Expiry.STAMP,"Missing pause day is stamped, not discarded");
        check(FocusRules.expiry(true,"",today)==FocusRules.Expiry.STAMP,"Empty pause day is stamped");
        check(FocusRules.expiry(true,"not-a-day",today)==FocusRules.Expiry.STAMP,"Unreadable pause day is stamped");
        check(FocusRules.expiry(true,LocalDate.of(2026,12,31).toString(),LocalDate.of(2027,1,1))==FocusRules.Expiry.DISCARD,"Year end rolls over");

        // Stopwatch elapsed time: saved total plus the running stretch.
        check(FocusRules.stopwatchElapsed(false,0,1000,1000)==0,"Just started");
        check(FocusRules.stopwatchElapsed(false,0,1000,61000)==60000,"Running one minute");
        check(FocusRules.stopwatchElapsed(false,120000,5000,35000)==150000,"Resumed after a pause adds to the saved total");
        check(FocusRules.stopwatchElapsed(true,120000,5000,999999)==120000,"A paused stopwatch does not advance");
        check(FocusRules.stopwatchElapsed(false,-5,10,5)==0,"Negative values never reduce below zero");

        // Credited seconds: whole seconds, clamped to a day, nothing for under a second.
        check(FocusRules.creditedSeconds(0)==0&&FocusRules.creditedSeconds(999)==0,"Under one second records nothing");
        check(FocusRules.creditedSeconds(1000)==1&&FocusRules.creditedSeconds(20*60*1000L+999)==1200,"Whole seconds, 20 minutes");
        check(FocusRules.creditedSeconds(-1)==0,"Negative elapsed records nothing");
        check(FocusRules.creditedSeconds(40L*3600*1000)==FocusRules.MAX_STOPWATCH_SECONDS,"Clamped to one day");

        // Countdown elapsed, used when a paused or cancelled countdown is discarded.
        check(FocusRules.countdownElapsed(15,15*60000L)==0,"Untouched countdown");
        check(FocusRules.countdownElapsed(15,5*60000L)==10*60000L,"Ten of fifteen minutes elapsed");
        check(FocusRules.countdownElapsed(15,0)==15*60000L,"Finished countdown");
        check(FocusRules.countdownElapsed(15,99*60000L)==0,"Remaining above total clamps to zero");

        // Screen pinning: sessions saved before the choice existed keep pinning; only an explicit off skips it.
        check(FocusRules.pinned(null),"Legacy session pins");
        check(FocusRules.pinned(true),"Pin on");
        check(!FocusRules.pinned(false),"Pin off");

        // Clock text.
        check(FocusRules.clock(0).equals("00:00")&&FocusRules.clock(65).equals("01:05"),"Minutes and seconds");
        check(FocusRules.clock(3599).equals("59:59")&&FocusRules.clock(3600).equals("1:00:00")&&FocusRules.clock(3725).equals("1:02:05"),"Hours appear from one hour");
        check(FocusRules.clock(-3).equals("00:00"),"Negative clock");
        System.out.println("PASS "+n+" focus timer rule assertions");
    }
}

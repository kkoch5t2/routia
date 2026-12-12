package app.routia;
import android.content.*;
import android.os.SystemClock;
import java.time.*;
/** Stopwatch mode and the midnight discard of a paused timer. Runs only in the dedicated emulator QA app (focus-store suite). */
final class FocusModesTest {
    int n;void check(boolean value,String label){n++;if(!value)throw new AssertionError(label);}
    int run(Context c){
        Store s=Store.get(c);LocalDate today=LocalDate.now(),yesterday=today.minusDays(1);
        if(Focus.exists(c))Focus.clear(c,true);
        long id=s.saveHabit(0,"","計測テスト","1分","time",15,"分");
        try{
            SharedPreferences p=Focus.prefs(c);
            // Stopwatch counts up, and finishing it records the elapsed minutes once, through the same path as a countdown.
            Focus.startStopwatch(c,id);
            check(Focus.exists(c)&&Focus.stopwatch(c)&&!Focus.paused(c),"Stopwatch starts running");
            check(Focus.remaining(c)==0&&!Focus.done(c),"A stopwatch has no end");
            check(!Focus.complete(c),"A countdown completion cannot finish a stopwatch");
            check(Focus.elapsed(c)<5000,"Stopwatch starts near zero");
            p.edit().putLong("since",SystemClock.elapsedRealtime()-20*60000L).commit();
            long running=Focus.elapsed(c);check(running>=20*60000L&&running<20*60000L+5000,"Stopwatch counts up from its start");
            Focus.pause(c);long paused=Focus.elapsed(c);SystemClock.sleep(150);
            check(Focus.paused(c)&&Focus.elapsed(c)==paused&&p.getString("pausedDay","").equals(today.toString()),"Paused stopwatch is stable and remembers its pause day");
            Focus.resume(c);check(!Focus.paused(c)&&Focus.elapsed(c)>=paused&&Focus.elapsed(c)<paused+5000,"Resume continues from the paused total");
            Focus.checkpoint(c);long saved=p.getLong("elapsed",-1);p.edit().putInt("boot",-99).commit();
            check(Focus.paused(c)&&Focus.elapsed(c)==saved&&saved>=20*60000L,"Reboot restores the stopwatch checkpoint as paused");
            check(p.getString("pausedDay","").equals(today.toString()),"Reboot pause keeps the day of its last checkpoint");
            Focus.resume(c);
            check(Focus.finishStopwatch(c),"Finishing the stopwatch records it");
            Store.Entry entry=s.entry(id,today);
            check(entry.amount()>=20d&&entry.amount()<20.1d,"Elapsed time is added to the day's minutes");
            check(entry.level()==2,"Meeting the daily target is derived from the measured time");
            check(!Focus.finishStopwatch(c),"Finishing twice cannot double count");
            check(s.focused(id,today,today)>=1200&&s.focused(id,today,today)<1205,"Measured time is a completed session");
            Focus.clear(c,false);
            check(!Focus.exists(c),"Cleared after finishing");

            // Under one second records nothing and leaves no completed session.
            double before=s.entry(id,today).amount();int sessions=s.focused(id,today,today);
            Focus.startStopwatch(c,id);check(!Focus.finishStopwatch(c),"Under one second records nothing");Focus.clear(c,true);
            check(s.entry(id,today).amount()==before&&s.focused(id,today,today)==sessions,"An empty stopwatch changes no record");

            // A paused timer is discarded when its pause day is over, and nothing is credited.
            Focus.startStopwatch(c,id);p.edit().putLong("since",SystemClock.elapsedRealtime()-30*60000L).commit();Focus.pause(c);
            check(Focus.exists(c)&&Focus.paused(c),"Paused today survives today");
            p.edit().putString("pausedDay",yesterday.toString()).commit();
            check(!Focus.exists(c)&&p.getLong("session",0)==0,"A stopwatch paused yesterday is discarded");
            check(s.entry(id,today).amount()==before&&s.focused(id,today,today)==sessions&&s.focused(id,yesterday,yesterday)==0,"Discarding credits nothing");
            Focus.start(c,id,25);Focus.pause(c);p.edit().putString("pausedDay",yesterday.toString()).commit();
            check(Focus.expire(c)&&!Focus.exists(c),"expire() discards a countdown paused yesterday");
            check(s.entry(id,today).amount()==before&&s.focused(id,today,today)==sessions,"Discarded countdown credits nothing");
            check(!Focus.expire(c),"Nothing to expire is a no-op");

            // Running sessions and a legacy pause without a day are never discarded on a guess.
            Focus.start(c,id,25);p.edit().putString("pausedDay",yesterday.toString()).commit();
            check(Focus.exists(c)&&!Focus.paused(c),"A running timer is not discarded");
            Focus.pause(c);p.edit().remove("pausedDay").commit();
            check(Focus.exists(c)&&p.getString("pausedDay","").equals(today.toString()),"A legacy pause is stamped with today, not discarded");
            Focus.clear(c,true);

            // A new timer can start after a stale one was discarded; a countdown still completes as before.
            Focus.startStopwatch(c,id);Focus.pause(c);p.edit().putString("pausedDay",yesterday.toString()).commit();
            Focus.start(c,id,1);check(Focus.exists(c)&&!Focus.stopwatch(c),"A stale pause no longer blocks a new timer");
            p.edit().putLong("end",SystemClock.elapsedRealtime()-1).commit();
            check(Focus.complete(c)&&!Focus.complete(c),"A countdown still completes exactly once");
            check(s.entry(id,today).amount()==before+1,"Countdown still appends its minutes");
            Focus.clear(c,false);
            // Screen pinning is a per-timer choice: the default and legacy sessions pin, an explicit off does not, and the choice is remembered.
            boolean keptDefault=Focus.pinDefault(c);
            Focus.start(c,id,1);check(Focus.pinned(c)&&Focus.pinDefault(c),"Default start pins");Focus.clear(c,true);
            Focus.start(c,id,1,false);check(!Focus.pinned(c)&&!Focus.pinDefault(c),"A countdown can start without pinning, and the choice is remembered");
            Focus.pause(c);Focus.resume(c);check(!Focus.pinned(c),"Pause and resume keep the choice");Focus.clear(c,true);
            check(!Focus.pinDefault(c),"The remembered choice outlives the session");
            Focus.startStopwatch(c,id,false);check(!Focus.pinned(c),"A stopwatch can start without pinning");Focus.clear(c,true);
            Focus.startStopwatch(c,id,true);check(Focus.pinned(c)&&Focus.pinDefault(c),"A stopwatch can start with pinning");
            p.edit().remove("pin").commit();check(Focus.pinned(c),"A session saved before the choice existed still pins");Focus.clear(c,true);
            c.getSharedPreferences("focus_options",Context.MODE_PRIVATE).edit().putBoolean("pin",keptDefault).commit();
            return n;
        }finally{if(Focus.exists(c))Focus.clear(c,true);s.delete(id);}
    }
}

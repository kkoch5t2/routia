package app.routia;

import android.Manifest;
import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.text.InputFilter;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

public class MainActivity extends Activity {
    @Override protected void attachBaseContext(android.content.Context base){super.attachBaseContext(AppLanguage.wrap(base));}
    int BG,INK,GREEN,MUTED,PALE;
    private LinearLayout root,content;Store store;private int page;private boolean registered;
    private LocalDate displayedDay;
    private boolean showOnlyUnfinished;
    private final Map<Long,HistorySelection> historySelections=new HashMap<>();
    private long chartHabit=-1,reportTask;
    private int reportYear,reportMonth,renderVersion;
    private long reportPage,reportPages=1;
    AlertDialog reportPageDialog;
    AlertDialog reviewFeatureDialog;
    private Runnable reviewFeatureRefresh;
    EditText reportPageInput;
    private int resumeScrollY;
    Dialog recordCorrectionDialog;
    Ui.FormDialog reminderDialog;
    TimePickerDialog reminderTimePicker;
    int[] reminderDraft;
    int reminderPickerSlot=-1;
    private Runnable reminderRowsRefresh;
    private static final class HistorySelection {int period;LocalDate anchor;HistorySelection(int p,LocalDate a){period=p;anchor=a;}}
    private final HabitDataTransfer dataTransfer=new HabitDataTransfer(this);
    private final TodayHabitOrder todayHabitOrder=new TodayHabitOrder(this);
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Runnable dayCheck=new Runnable(){public void run(){if(!LocalDate.now().equals(displayedDay)){Reminders.all(MainActivity.this);HabitWidget.update(MainActivity.this);render();}handler.postDelayed(this,15000);}};
    private final BroadcastReceiver changes=new BroadcastReceiver(){public void onReceive(Context c,Intent i){render();}};
    int dp(float n){return Ui.dp(this,n);}TextView text(String s,int size,int color,boolean bold){return Ui.text(this,s,size,color,bold);}
    LinearLayout column(){return Ui.col(this);}void space(LinearLayout l,int h){Ui.gap(l,h);}private android.graphics.drawable.GradientDrawable shape(int color,int radius){return Ui.bg(this,color,radius);}
    LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    TextView button(String s,boolean primary,Runnable a){return Ui.button(this,s,primary,a);}
    static Intent settingsIntent(Context c){return new Intent(c,MainActivity.class).setAction("app.routia.OPEN_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);}
    void sub(LinearLayout l,String s){l.addView(text(s,13,MUTED,false));}
    private void sectionHeading(LinearLayout l,String label){l.addView(text(label,13,GREEN,true));space(l,4);}
    LinearLayout card(LinearLayout parent){LinearLayout l=column();l.setPadding(dp(18),dp(18),dp(18),dp(18));l.setBackground(shape(Color.WHITE,24));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.bottomMargin=dp(14);parent.addView(l,p);return l;}
    private void header(String eyebrow,String title,String body){sub(content,eyebrow);space(content,7);content.addView(text(title,28,INK,true));space(content,10);sub(content,body);space(content,22);}
    @Override public void onCreate(Bundle b){AppColors.applyTheme(this);super.onCreate(b);BG=Ui.surface(this,Ui.BG);INK=Ui.ink(this,Ui.INK);GREEN=Ui.ink(this,Ui.GREEN);MUTED=Ui.ink(this,Ui.MUTED);PALE=Ui.surface(this,Ui.PALE);store=Store.get(this);if(b!=null){page=b.getInt("page");resumeScrollY=b.getInt("scroll");reportTask=b.getLong("report_task",0);reportYear=b.getInt("report_year",0);reportMonth=b.getInt("report_month",0);reportPage=Math.max(0,b.getLong("report_page",0));}
        if (b != null) {
            showOnlyUnfinished = b.getBoolean("today_unfinished");
            dataTransfer.restoreState(b);
        }
        if(this instanceof AchievementChartsActivity){chartHabit=getIntent().getLongExtra("chart_habit",-1);if(store.habit(chartHabit)==null){finish();return;}}
        getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);if(Build.VERSION.SDK_INT>=27)getWindow().getDecorView().setSystemUiVisibility(Ui.night(this)?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        root=column();root.setBackgroundColor(BG);root.setFitsSystemWindows(true);setContentView(root);
        root.setOnApplyWindowInsetsListener((v,i)->{if(Build.VERSION.SDK_INT>=30){android.graphics.Insets b1=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()|WindowInsets.Type.ime());v.setPadding(b1.left,b1.top,b1.right,b1.bottom);}else v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());return i;});
        openWidget(getIntent());Reminders.all(this);HabitWidget.update(this);render();handleFocus(getIntent());
        if(page==3&&b!=null&&b.containsKey("report_page_draft")){String draft=b.getString("report_page_draft");root.post(()->showPageJump(draft));}
        if(b!=null&&b.containsKey("reminder_draft")){int[] draft=b.getIntArray("reminder_draft");int y=b.getInt("reminder_scroll");Bundle picker=b.getBundle("reminder_picker");int slot=b.getInt("reminder_picker_slot",-1);if(draft!=null&&draft.length<=ReminderTimes.MAX)root.post(()->showReminderTimes(draft,y,picker,slot));}
    }
    @Override public void onNewIntent(Intent i){super.onNewIntent(i);setIntent(i);if(openWidget(i))render();else handleFocus(i);}
    private boolean openWidget(Intent i){if("app.routia.OPEN_SETTINGS".equals(i.getAction())){i.setAction(null);page=2;resumeScrollY=0;return true;}if(ProgressWidget.OPEN.equals(i.getAction())){i.setAction(null);page=1;return true;}if("app.routia.OPEN_TODAY".equals(i.getAction())){i.setAction(null);page=0;return true;}return false;}
    private void handleFocus(Intent i){long id=i.getLongExtra("focusDone",-1);if(id<0)return;i.removeExtra("focusDone");Store.Habit h=store.habit(id);if(h==null)return;render();
        if(i.getBooleanExtra("focusSameDay",true)){Feedback.deliver(this,root,false,S.s(R.string.main_activity_001));if(i.getBooleanExtra("focusCelebrate",false))Celebration.show(this,h,store.level(id,LocalDate.now()),false,()->{page=1;render();});}
        else Ui.show(Ui.sheet(this,"FOCUS COMPLETE",S.s(R.string.main_activity_002),S.s(R.string.main_activity_003),"OK",null),this);
    }
    @Override public void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);
        b.putBoolean("today_unfinished",showOnlyUnfinished);
        dataTransfer.saveState(b);
        if(reminderDialog!=null&&reminderDialog.isShowing()){b.putIntArray("reminder_draft",reminderDraft.clone());b.putInt("reminder_scroll",reminderDialog.formScroll.getScrollY());if(reminderTimePicker!=null&&reminderTimePicker.isShowing()){b.putBundle("reminder_picker",reminderTimePicker.onSaveInstanceState());b.putInt("reminder_picker_slot",reminderPickerSlot);}}b.putLong("report_task",reportTask);b.putInt("report_year",reportYear);b.putInt("report_month",reportMonth);b.putLong("report_page",reportPage);if(reportPageDialog!=null&&reportPageDialog.isShowing()&&reportPageInput!=null)b.putString("report_page_draft",reportPageInput.getText().toString());b.putInt("page",page);b.putInt("scroll",content!=null&&content.getParent() instanceof ScrollView?((ScrollView)content.getParent()).getScrollY():resumeScrollY);}
    @Override public void onResume(){super.onResume();if(store==null)return;historySelections.clear();Reminders.all(this);HabitWidget.update(this);ReportNotices.deliverPending(this);render();if(content.getParent() instanceof ScrollView){ScrollView sc=(ScrollView)content.getParent();Ui.restoreScroll(sc,resumeScrollY);}IntentFilter f=new IntentFilter("app.routia.CHANGED");if(Build.VERSION.SDK_INT>=33)registerReceiver(changes,f,Context.RECEIVER_NOT_EXPORTED);else legacyRegister(f);registered=true;handler.postDelayed(dayCheck,15000);}
    @android.annotation.SuppressLint("UnspecifiedRegisterReceiverFlag") private void legacyRegister(IntentFilter f){registerReceiver(changes,f,getPackageName()+".INTERNAL",null);}
    @Override public void onPause(){if(content!=null&&content.getParent() instanceof ScrollView)resumeScrollY=((ScrollView)content.getParent()).getScrollY();if(reviewFeatureDialog!=null)reviewFeatureDialog.dismiss();handler.removeCallbacks(dayCheck);if(registered){unregisterReceiver(changes);registered=false;}super.onPause();}
    @Override protected void onDestroy(){dataTransfer.dismissDialogs();if(reminderTimePicker!=null)reminderTimePicker.dismiss();if(reminderDialog!=null)reminderDialog.dismiss();if(recordCorrectionDialog!=null)recordCorrectionDialog.dismiss();if(reportPageDialog!=null)reportPageDialog.dismiss();super.onDestroy();Celebration.dismiss(this);handler.removeCallbacksAndMessages(null);}
    void render(){if(root==null)return;renderVersion++;store.evaluateTickets(LocalDate.now());displayedDay=LocalDate.now();root.removeAllViews();LinearLayout head=row();head.setPadding(dp(23),dp(17),dp(23),dp(12));Mascot ruti=new Mascot(this,Mascot.AVATAR);ruti.setId(R.id.ruti_header);ruti.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);ruti.setContentDescription(S.s(R.string.main_activity_004));ruti.setFocusable(true);ruti.setOnClickListener(v->Mascot.intro(this));LinearLayout.LayoutParams portrait=new LinearLayout.LayoutParams(dp(38),dp(42));portrait.rightMargin=dp(8);head.addView(ruti,portrait);LinearLayout brand=column();brand.addView(text("Routia",24,GREEN,true));brand.addView(text(S.s(R.string.main_activity_005),10,MUTED,false));head.addView(brand,new LinearLayout.LayoutParams(0,-2,1));head.addView(text(displayedDay.format(DateTimeFormatter.ofPattern(S.s(R.string.main_activity_006),S.locale())),12,MUTED,false));root.addView(head);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);content=column();content.setPadding(dp(20),dp(8),dp(20),dp(22));scroll.addView(content);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        if(chartHabit>=0){
            chartHistory(store.habit(chartHabit));LinearLayout foot=column();foot.setPadding(dp(20),dp(8),dp(20),dp(16));
            foot.addView(button(S.s(R.string.main_activity_007),false,this::finish));root.addView(foot);root.requestApplyInsets();return;
        }
        if(page==0)today();else if(page==1)history();else if(page==3)reviewHub();else settings();
        LinearLayout nav=row();nav.setTag("main_navigation");nav.setPadding(dp(10),dp(8),dp(10),dp(10));
        String[] labels={S.s(R.string.main_activity_008),S.s(R.string.main_activity_009),S.s(R.string.main_activity_010),S.s(R.string.main_activity_011)},tags={"nav_today","nav_achievements","nav_review","nav_settings"};
        int[] pages={0,1,3,2};
        for(int j=0;j<labels.length;j++){
            final int at=pages[j];View tab;
            if(at==3)tab=new PaidReviewTab(this,page==at,()->{page=at;render();});
            else{
                TextView title=button(labels[j],page==at,()->{page=at;render();});
                title.setTag(tags[j]);title.setSelected(page==at);title.setTextSize(14);title.setMinHeight(dp(66));
                title.setPadding(dp(6),dp(10),dp(6),dp(10));tab=title;
            }
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(dp(3),0,dp(3),0);nav.addView(tab,lp);
        }
        root.addView(nav);root.requestApplyInsets();
    }
    private void today(){
        List<Store.Habit> habits = todayHabitOrder.habits();
        List<Store.Habit> unfinished = new ArrayList<>();
        for (Store.Habit habit : habits) {
            if (store.level(habit.id(),displayedDay) == 0) unfinished.add(habit);
        }
        int capacity = Rules.MAX_HABITS;
        int done = habits.size() - unfinished.size();
        boolean all=!habits.isEmpty()&&done==habits.size();int hour=LocalTime.now().getHour();int minute=hour*60+LocalTime.now().getMinute();int[] notify=Reminders.times(this);int reminderStage=ReminderTimes.stageAt(minute,notify);int accent=all?GREEN:reminderStage>=2?0xffAD493D:reminderStage==1?0xffA66B29:GREEN;
        header("SMALL STEPS. REAL PROGRESS.",all?S.s(R.string.main_activity_012):reminderStage>=2?S.s(R.string.main_activity_013):S.s(R.string.main_activity_014),all?S.s(R.string.main_activity_015):S.s(R.string.main_activity_016));
        if(!habits.isEmpty()){
            LinearLayout summary=card(content);LinearLayout r=row();r.addView(text(all?"TODAY COMPLETE":"TODAY'S PROGRESS",11,accent,true),new LinearLayout.LayoutParams(0,-2,1));r.addView(text(done+" / "+habits.size(),25,accent,true));summary.addView(r);space(summary,12);
            ProgressBar progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);progress.setMax(habits.size());progress.setProgress(done);progress.setProgressTintList(android.content.res.ColorStateList.valueOf(accent));summary.addView(progress,new LinearLayout.LayoutParams(-1,dp(7)));space(summary,12);
            sub(summary,all?S.s(R.string.main_activity_017):notify.length==0?S.s(R.string.main_activity_018):reminderStage>=2?S.s(R.string.main_activity_019):S.f(R.string.main_today_notice,Reminders.timesLabel(this)));
        }
        if(Focus.exists(this)){LinearLayout f=card(content);boolean watch=Focus.stopwatch(this),paused=Focus.paused(this);long ms=watch?Focus.elapsed(this):0,seconds=watch?ms/1000:(Focus.remaining(this)+999)/1000;f.addView(text(paused?S.s(R.string.main_activity_020):watch?S.s(R.string.timer_stopwatch_running):S.s(R.string.main_activity_021),19,INK,true));space(f,8);sub(f,S.f(watch?R.string.main_timer_elapsed:R.string.main_timer_remaining,seconds/60,seconds%60,paused?S.s(R.string.main_activity_022):S.s(R.string.main_activity_023)));if(paused){space(f,6);sub(f,S.s(R.string.timer_paused_discard));}space(f,12);f.addView(button(paused?S.s(R.string.main_activity_024):S.s(R.string.main_activity_025),true,()->startActivity(new Intent(this,FocusActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))));if(watch&&paused){space(f,8);f.addView(button(S.s(R.string.timer_stopwatch_finish),false,()->Ui.show(Ui.sheet(this,"TIMER",S.s(R.string.timer_stopwatch_finish_title),S.f(R.string.timer_stopwatch_finish_message,FocusRules.clock(ms/1000)),S.s(R.string.timer_stopwatch_finish_ok),this::saveStopwatchHere),this)));}space(f,8);f.addView(button(S.s(R.string.main_activity_026),false,()->Ui.show(Ui.sheet(this,"TIMER",S.s(R.string.main_activity_027),watch?S.s(R.string.timer_stopwatch_cancel_message):S.s(R.string.main_activity_028),S.s(R.string.main_activity_029),()->{Focus.clear(this,true);render();}),this)));}
        if (habits.size() > 1) {
            content.addView(button(S.s(R.string.main_activity_030), false, todayHabitOrder::edit));
            space(content, 12);
        }
        if (!habits.isEmpty()) {
            LinearLayout habitList = column();
            content.addView(habitList);
            renderTodayHabitList(habitList,habits,unfinished);
        }
        if(habits.size()<capacity){if(habits.isEmpty()){LinearLayout c=card(content);c.addView(new Mascot(this,Mascot.WELCOME),new LinearLayout.LayoutParams(-1,dp(100)));c.addView(text(S.s(R.string.main_activity_031),21,INK,true));space(c,10);sub(c,S.s(R.string.main_activity_032));space(c,18);c.addView(button(S.s(R.string.main_activity_033),true,()->editor(null,null)));space(c,9);c.addView(button(S.s(R.string.main_activity_034),false,()->editor(null,S.s(R.string.main_activity_035))));}else content.addView(button(S.f(R.string.main_add_habit_count,habits.size(),capacity),false,()->editor(null,null)));}
        else sub(content,S.f(R.string.main_habit_count,habits.size(),capacity));
        space(content,16);int tip=displayedDay.getDayOfYear()%Learn.tips().length;content.addView(button(Learn.tips()[tip][0],false,()->Learn.show(this,tip)));
        if(!habits.isEmpty()&&notify.length>0){
            if(!Reminders.allowed(this)){
                space(content,12);content.addView(button(S.s(R.string.main_activity_036),false,this::notificationPermission));
            }else if(Reminders.channelBlocked(this)){
                space(content,12);content.addView(button(S.s(R.string.main_activity_037),false,this::openReminderChannelSettings));
            }
        }
    }
    private void renderTodayHabitList(LinearLayout list,List<Store.Habit> habits,List<Store.Habit> unfinished) {
        list.removeAllViews();
        LinearLayout filters = row();
        list.addView(filters);
        todayHabitFilter(filters,list,S.s(R.string.main_activity_038),false,habits,unfinished);
        todayHabitFilter(filters,list,S.s(R.string.main_activity_039),true,habits,unfinished);
        space(list,10);
        if (showOnlyUnfinished && unfinished.isEmpty()) {
            LinearLayout empty = card(list);
            sub(empty,S.s(R.string.main_activity_040));
        }
        for (Store.Habit habit : showOnlyUnfinished ? unfinished : habits) habitCard(list,habit);
    }

    private void todayHabitFilter(LinearLayout filters,LinearLayout list,String label,boolean unfinishedOnly,
            List<Store.Habit> habits,List<Store.Habit> unfinished) {
        boolean selected = showOnlyUnfinished == unfinishedOnly;
        TextView toggle = button(label,selected,() -> {
            if (showOnlyUnfinished == unfinishedOnly) return;
            showOnlyUnfinished = unfinishedOnly;
            renderTodayHabitList(list,habits,unfinished);
        });
        toggle.setSelected(selected);
        LinearLayout.LayoutParams position = new LinearLayout.LayoutParams(0,-2,1);
        position.setMargins(dp(3),0,dp(3),0);
        filters.addView(toggle,position);
    }

    private void habitCard(LinearLayout parent,Store.Habit h){
        Store.Metric metric=store.metric(h.id());Store.Entry entry=store.entry(h.id(),displayedDay);boolean check=metric.kind().equals("check"),timed=metric.kind().equals("time");
        LinearLayout c=card(parent),top=row();top.addView(text(check?(entry.level()>0?Rules.grade(entry.level()):S.s(R.string.main_activity_041)):S.s(R.string.main_activity_042),13,GREEN,true),new LinearLayout.LayoutParams(0,-2,1));top.addView(button(S.s(R.string.main_activity_043),false,()->manageHabit(h)));c.addView(top);space(c,10);c.addView(text(h.goal(),24,INK,true));space(c,10);
        String description=store.description(h.id());
        if(!description.isEmpty()){
            sectionHeading(c,S.s(R.string.main_activity_044));
            TextView body=text(description,13,MUTED,false);body.setMaxLines(3);body.setEllipsize(android.text.TextUtils.TruncateAt.END);c.addView(body);
            if(description.length()>60||description.contains("\n")){
                TextView toggle=text(S.s(R.string.main_activity_045),13,GREEN,true);toggle.setGravity(Gravity.CENTER_VERTICAL);toggle.setMinHeight(dp(44));toggle.setFocusable(true);
                toggle.setContentDescription(S.s(R.string.main_activity_046));toggle.setOnClickListener(v->{boolean expanded=body.getMaxLines()!=Integer.MAX_VALUE;body.setMaxLines(expanded?Integer.MAX_VALUE:3);body.setEllipsize(expanded?null:android.text.TextUtils.TruncateAt.END);toggle.setText(expanded?S.s(R.string.main_activity_047):S.s(R.string.main_activity_045));toggle.setContentDescription(expanded?S.s(R.string.main_activity_048):S.s(R.string.main_activity_046));});
                c.addView(toggle);
            }
            space(c,18);
        }
        Set<LocalDate> days=achieved(h);sectionHeading(c,S.s(R.string.main_activity_049));sub(c,Rules.summary(Progress.streak(days,store.ticketDays(h.id()),displayedDay),days.size()));space(c,18);
        sectionHeading(c,S.s(R.string.main_activity_050));
        if(!check){
            sub(c,entry.amount()==null||entry.amount()<=0?S.s(R.string.main_activity_051):S.f(R.string.main_today_amount,Rules.amountEmoji(entry.amount(),metric.target()),Ui.number(entry.amount())+Ui.unit(metric.unit())));
            if(metric.target()>0){space(c,18);sectionHeading(c,S.s(R.string.main_activity_052));sub(c,(timed?"⏱️":"🔢")+Ui.number(metric.target())+Ui.unit(metric.unit()));}
            space(c,18);
            todayReviewButton(c,h);
            if(timed){c.addView(button(entry.amount()==null?S.s(R.string.main_activity_053):S.s(R.string.main_activity_054),true,()->startFocus(h)));space(c,10);}
            c.addView(button(entry.amount()==null?(timed?S.s(R.string.main_activity_055):S.s(R.string.main_activity_056)):S.s(R.string.main_activity_057),!timed,()->details(h)));
            if(!entry.note().isEmpty()){space(c,12);sub(c,entry.note());}
            return;
        }
        sub(c,entry.level()==0?S.s(R.string.main_activity_051):entry.level()==Rules.FULL?S.s(R.string.main_activity_058):Rules.grade(entry.level()));space(c,18);
        sectionHeading(c,S.s(R.string.main_activity_052));
        Store.Goals goals=store.goals(h.id());
        sub(c,S.f(R.string.main_criterion_mini,goals.minimum().isEmpty()?S.s(R.string.main_activity_059):goals.minimum()));space(c,5);
        sub(c,S.f(R.string.main_criterion_goal,goals.full().isEmpty()?S.s(R.string.main_activity_059):goals.full()));if(!goals.extra().isEmpty()){space(c,5);sub(c,S.f(R.string.main_criterion_extra,goals.extra()));}space(c,14);
        todayReviewButton(c,h);
        if(entry.level()==0){
            for(int level:new int[]{1,2,3}){final int chosen=level;c.addView(Ui.achievement(this,level,()->mark(h,chosen)));space(c,10);}
        }else{
            if(Rules.celebrationEligible(metric.kind(),metric.target(),entry.level(),entry.amount())){c.addView(button(S.s(R.string.main_activity_060),true,()->Celebration.show(this,h,entry.level(),false,()->{page=1;render();})));space(c,10);}
            c.addView(button(S.s(R.string.main_activity_061),false,()->correct(h)));space(c,10);c.addView(button(entry.note().isEmpty()?S.s(R.string.main_activity_062):S.s(R.string.main_activity_063),false,()->details(h)));
            if(!entry.note().isEmpty()){space(c,12);sub(c,entry.note());}
        }
    }
    private void todayReviewButton(LinearLayout c,Store.Habit h){
        try(ReportStore reports=new ReportStore(this)){
            ReportStore.Item ready=reports.latestCompletedOn(h.id(),displayedDay);
            if(ready!=null){c.addView(button(S.s(R.string.main_activity_064),false,()->startActivity(ReportActivity.intent(this,h.id(),ready.id()))));space(c,10);}
        }
    }
    private void manageHabit(Store.Habit h){
        Dialog d=new Dialog(this);LinearLayout box=column();box.setPadding(dp(24),dp(24),dp(24),dp(24));box.setBackground(shape(Color.WHITE,24));box.addView(text(h.goal(),23,INK,true));space(box,20);box.addView(button(S.s(R.string.main_activity_065),true,()->{d.dismiss();editor(h,null);}));space(box,20);
        Switch reportSwitch=new Switch(this);reportSwitch.setText(S.s(R.string.main_activity_066));reportSwitch.setTextColor(INK);reportSwitch.setMinHeight(dp(56));reportSwitch.setChecked(ReportSettings.habitEnabled(this,h.id()));
        final boolean[] reportChanging={false};
        reportSwitch.setOnCheckedChangeListener((v,on)->{
            if(reportChanging[0])return;
            if(!on){ReportSettings.saveOptions(this,ReportSettings.options(this),java.util.Collections.singletonMap(h.id(),false));return;}
            synchronized(ReportSettings.class){
                if(!ReportSettings.featureEnabled(this)){ReportSettings.saveOptions(this,ReportSettings.options(this),java.util.Collections.singletonMap(h.id(),true));return;}
            }
            reportChanging[0]=true;reportSwitch.setChecked(false);reportChanging[0]=false;
            ReportBudget.Options options=ReportSettings.options(this);
            java.util.List<String> enabledGoals=new java.util.ArrayList<>();
            for(Store.Habit target:store.habits())if(target.id()==h.id()||ReportSettings.habitEnabled(this,target.id()))enabledGoals.add(target.goal());
            ReportConsent.settings(this,options,enabledGoals,()->{
                if(!options.equals(ReportSettings.options(this))){Toast.makeText(this,S.s(R.string.main_activity_067),Toast.LENGTH_LONG).show();return;}
                ReportSettings.saveOptions(this,options,java.util.Collections.singletonMap(h.id(),true));
                reportChanging[0]=true;reportSwitch.setChecked(true);reportChanging[0]=false;
            });
        });
        box.addView(reportSwitch);space(box,8);sub(box,S.s(R.string.main_activity_068));
        space(box,10);box.addView(button(S.s(R.string.main_activity_069),false,()->{d.dismiss();openReportSettings();}));
        space(box,28);Ui.divider(box);space(box,24);box.addView(text(S.s(R.string.main_activity_070),16,Ui.RED,true));space(box,8);sub(box,S.s(R.string.main_activity_071));

        space(box,16);box.addView(Ui.danger(this,S.s(R.string.main_activity_072),() -> confirmHabitDeletion(h,d)));
        space(box,28);box.addView(button(S.s(R.string.main_activity_047),false,d::dismiss));ScrollView scroll=new ScrollView(this);scroll.addView(box);d.setContentView(scroll);d.getWindow().setBackgroundDrawableResource(android.R.color.transparent);Ui.show(d,this);
    }
    private void confirmHabitDeletion(Store.Habit habit,Dialog management) {
        if (Focus.exists(this) && Focus.prefs(this).getLong("habit",-1)==habit.id()) {
            Toast.makeText(this,S.s(R.string.main_activity_073),Toast.LENGTH_LONG).show();
            return;
        }

        long count;
        try {
            count = store.countHabitRecords(habit.id());
        } catch (android.database.sqlite.SQLiteException failure) {
            Toast.makeText(this,S.s(R.string.main_activity_074),Toast.LENGTH_LONG).show();
            return;
        }
        String message = S.p(R.plurals.main_delete_message, count, habit.goal(), count);
        Ui.show(Ui.sheet(this,"",S.s(R.string.main_activity_075),message,S.s(R.string.main_activity_076),() -> {
            Reminders.cancel(this,habit.id());
            store.delete(habit.id());
            ReportSettings.prefs(this).edit()
                .remove("habit_enabled_" + habit.id())
                .remove("habit_from_" + habit.id()).apply();
            ReportJob.schedule(this);
            try (ReportStore reports = new ReportStore(this)) {
                reports.dropHabit(habit.id());
            }
            Reminders.all(this);
            HabitWidget.update(this);
            management.dismiss();
            render();
        }),this);
    }

    private void mark(Store.Habit h,int level){try{Store.Result r=store.record(h.id(),LocalDate.now(),level,false);HabitWidget.update(this);Reminders.refreshVisible(this);render();if(r.changed()){Feedback.deliver(this,root,r.recovery(),Rules.feedback(r.recovery(),r.level()));if(r.level()>=Rules.FULL)Celebration.show(this,h,r.level(),r.recovery(),()->{page=1;render();});}}catch(IllegalArgumentException e){Toast.makeText(this,e.getMessage(),Toast.LENGTH_LONG).show();}}
    private void correct(Store.Habit h){
        if(!store.metric(h.id()).kind().equals("check")){details(h);return;}
        LocalDate day=LocalDate.now();Dialog[] dialog={null};LinearLayout form=column();sub(form,S.s(R.string.main_activity_077));space(form,16);RadioGroup choices=new RadioGroup(this);int current=store.level(h.id(),day);
        Store.Goals goals=store.goals(h.id());
        for(int level:new int[]{1,2,3}){RadioButton r=Ui.choice(this,Rules.grade(level),level==1?goals.minimum():level==2?goals.full():goals.extra());r.setTag(level);Ui.insetChoiceIndicator(r,12);choices.addView(r);if(current==level)choices.check(r.getId());}
        choices.setOnCheckedChangeListener((g,id)->Ui.highlightGrades(g));Ui.highlightGrades(choices);form.addView(choices);
        space(form,28);Ui.divider(form);space(form,20);sub(form,S.s(R.string.main_activity_078));space(form,12);
        form.addView(Ui.danger(this,S.s(R.string.main_activity_079),()->Ui.show(Ui.sheet(this,"",S.s(R.string.main_activity_080),S.s(R.string.main_activity_081),S.s(R.string.main_remove_record),()->{
            if(!LocalDate.now().equals(day)){dialog[0].dismiss();render();Toast.makeText(this,S.s(R.string.main_activity_082),Toast.LENGTH_LONG).show();return;}
            store.record(h.id(),day,0,true);HabitWidget.update(this);Reminders.refreshVisible(this);dialog[0].dismiss();render();Toast.makeText(this,S.s(R.string.main_activity_083),Toast.LENGTH_LONG).show();
        }),this)));
        dialog[0]=formDialog("EDIT RECORD",S.s(R.string.main_activity_084),form,S.s(R.string.main_activity_085),()->{
            if(!LocalDate.now().equals(day)){dialog[0].dismiss();render();Toast.makeText(this,S.s(R.string.main_activity_082),Toast.LENGTH_LONG).show();return;}
            RadioButton selected=choices.findViewById(choices.getCheckedRadioButtonId());store.record(h.id(),day,(Integer)selected.getTag(),true);HabitWidget.update(this);Reminders.refreshVisible(this);dialog[0].dismiss();render();Toast.makeText(this,S.s(R.string.main_activity_086),Toast.LENGTH_LONG).show();
        });recordCorrectionDialog=dialog[0];dialog[0].setOnDismissListener(d->recordCorrectionDialog=null);Ui.show(dialog[0],this);
    }
    private EditText input(LinearLayout l,String label,String hint,String value,int max){l.addView(text(label,13,GREEN,true));space(l,6);EditText e=new EditText(this);e.setTextSize(16);e.setTextColor(INK);e.setHint(hint);e.setHintTextColor(MUTED);e.setText(value);e.setMinHeight(dp(54));e.setPadding(dp(12),dp(11),dp(12),dp(11));e.setBackground(shape(BG,12));e.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);e.setMaxLines(5);e.setFilters(new InputFilter[]{new InputFilter.LengthFilter(max)});l.addView(e,new LinearLayout.LayoutParams(-1,-2));space(l,16);return e;}
    private EditText numeric(LinearLayout l,String label,String hint,String value){EditText e=input(l,label,hint,value,12);e.setInputType(android.text.InputType.TYPE_CLASS_NUMBER|android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);return e;}
    Dialog formDialog(String eyebrow,String title,LinearLayout form,String action,Runnable save){
        Ui.FormDialog d=new Ui.FormDialog(this);LinearLayout shell=column();shell.setPadding(dp(22),dp(22),dp(22),dp(18));shell.setBackground(shape(Color.WHITE,24));shell.setFocusableInTouchMode(true);shell.requestFocus();shell.addView(text(title,24,INK,true));space(shell,18);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(false);scroll.setScrollbarFadingEnabled(false);scroll.setClipToPadding(false);scroll.addView(form);shell.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));space(shell,12);Ui.divider(shell);space(shell,10);TextView notice=text("",13,Ui.RED,true);notice.setVisibility(View.GONE);shell.addView(notice);space(shell,10);
        shell.addView(button(action,true,()->{try{save.run();}catch(IllegalArgumentException e){d.showProblem(null,e.getMessage()==null?S.s(R.string.main_activity_087):e.getMessage());}catch(RuntimeException e){android.util.Log.w("RoutiaForm","Save failed: "+e.getClass().getSimpleName());d.showProblem(null,S.s(R.string.main_activity_088));}}),new LinearLayout.LayoutParams(-1,-2));space(shell,12);shell.addView(button(S.s(R.string.main_activity_089),false,d::dismiss),new LinearLayout.LayoutParams(-1,-2));
        int width=Math.min(getResources().getDisplayMetrics().widthPixels-dp(76),dp(516));form.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.AT_MOST),View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));d.desiredHeight=Math.min((int)(getResources().getDisplayMetrics().heightPixels*.90),Math.min(dp(760),form.getMeasuredHeight()+dp(310)));d.bind(form,scroll,notice);d.setContentView(shell);d.getWindow().setBackgroundDrawableResource(android.R.color.transparent);d.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);return d;
    }
    private void editor(Store.Habit h,String example){
        if(h==null&&store.habits().size()>=Rules.MAX_HABITS){Toast.makeText(this,S.s(R.string.main_activity_090),Toast.LENGTH_LONG).show();return;}Dialog[] d={null};LinearLayout form=column();
        sub(form,S.s(R.string.main_activity_091));space(form,14);EditText goal=input(form,S.s(R.string.main_activity_092),S.s(R.string.main_activity_093),h!=null?h.goal():example!=null?example:"",120);
        EditText description=input(form,S.s(R.string.main_activity_094),S.s(R.string.main_activity_095),h==null?"":store.description(h.id()),1000);
        description.setMinLines(3);description.setGravity(Gravity.TOP|Gravity.START);
        Store.Metric old=h==null?new Store.Metric("check",0,""):store.metric(h.id());Store.Goals prior=h==null?new Store.Goals(HabitDefaults.defaultMinimum(),HabitDefaults.defaultFull(),HabitDefaults.defaultExtra()):store.goals(h.id());
        form.addView(text(S.s(R.string.main_activity_096),18,INK,true));space(form,12);RadioGroup kinds=new RadioGroup(this);
        String[] names={S.s(R.string.main_activity_097),S.s(R.string.main_activity_098),S.s(R.string.main_activity_099)},descriptions={S.s(R.string.main_activity_100),S.s(R.string.main_activity_101),S.s(R.string.main_activity_102)},values={"check","time","count"};
        for(int at=0;at<3;at++){RadioButton r=Ui.choice(this,names[at],descriptions[at]);r.setTag(at);kinds.addView(r);if(values[at].equals(old.kind()))kinds.check(r.getId());}form.addView(kinds);space(form,12);
        LinearLayout criteria=column();criteria.addView(text(S.s(R.string.main_activity_103),18,INK,true));space(criteria,6);sub(criteria,S.s(R.string.main_activity_104));space(criteria,14);
        EditText minimum=input(criteria,S.s(R.string.main_activity_105),S.s(R.string.main_activity_106),prior.minimum(),120);
        EditText full=input(criteria,S.s(R.string.main_activity_107),S.s(R.string.main_activity_108),prior.full(),120);
        EditText extra=input(criteria,S.s(R.string.main_activity_109),S.s(R.string.main_activity_110),prior.extra(),120);
        sub(criteria,S.s(R.string.main_activity_111));form.addView(criteria);
        LinearLayout metric=column();EditText target=numeric(metric,S.s(R.string.main_activity_112),S.s(R.string.main_activity_113),old.target()>0?Ui.number(old.target()):"");
        LinearLayout unitBox=column();EditText unit=input(unitBox,S.s(R.string.main_activity_114),S.s(R.string.main_activity_115),old.kind().equals("count")?Ui.unitInput(old.unit()):S.s(R.string.main_activity_116),8);metric.addView(unitBox);sub(metric,S.s(R.string.main_activity_117));form.addView(metric);
        Runnable selection=()->{RadioButton chosen=kinds.findViewById(kinds.getCheckedRadioButtonId());int at=(Integer)chosen.getTag();criteria.setVisibility(at==0?View.VISIBLE:View.GONE);metric.setVisibility(at==0?View.GONE:View.VISIBLE);unitBox.setVisibility(at==2?View.VISIBLE:View.GONE);((TextView)metric.getChildAt(0)).setText(at==1?S.s(R.string.main_activity_118):S.s(R.string.main_activity_112));Ui.highlight(kinds);if(d[0]!=null)((Ui.FormDialog)d[0]).refreshNotice();};kinds.setOnCheckedChangeListener((g,id)->selection.run());selection.run();
        space(form,16);TextView expand=button(S.s(R.string.main_activity_119),false,()->{});form.addView(expand);space(form,12);LinearLayout optional=column();EditText cue=input(optional,S.s(R.string.main_activity_120),S.s(R.string.main_activity_121),h==null?"":h.cue(),120);optional.setVisibility(View.GONE);form.addView(optional);expand.setOnClickListener(v->{boolean open=optional.getVisibility()!=View.VISIBLE;optional.setVisibility(open?View.VISIBLE:View.GONE);expand.setText(open?S.s(R.string.main_activity_122):S.s(R.string.main_activity_119));});
        d[0]=formDialog("",h==null?S.s(R.string.main_activity_123):S.s(R.string.main_activity_124),form,S.s(R.string.main_activity_125),()->{
            Ui.FormDialog dialog=(Ui.FormDialog)d[0];RadioButton chosen=kinds.findViewById(kinds.getCheckedRadioButtonId());int at=(Integer)chosen.getTag();java.util.List<String> errors=new ArrayList<>();View first=null;Double amount=null;
            if(at!=0)try{amount=Inputs.number(target.getText().toString(),S.s(R.string.main_activity_126),0,1000000,false,true);}catch(IllegalArgumentException e){errors.add(e.getMessage());if(first==null)first=target;}
            if(!errors.isEmpty()){dialog.showProblem(first,String.join("\n",errors));return;}
            if(h!=null&&Focus.exists(this)&&Focus.prefs(this).getLong("habit",-1)==h.id()&&!old.kind().equals(values[at])){dialog.showProblem(kinds,S.s(R.string.main_activity_127));return;}
            try{store.saveConfiguredHabit(h==null?0:h.id(),cue.getText().toString(),goal.getText().toString(),minimum.getText().toString(),full.getText().toString(),extra.getText().toString(),values[at],amount==null?0:amount,at==0?"":at==1?S.s(R.string.main_activity_128):Inputs.clean(unit.getText().toString()),description.getText().toString());Reminders.all(this);HabitWidget.update(this);d[0].dismiss();render();Toast.makeText(this,S.s(R.string.main_activity_129),Toast.LENGTH_SHORT).show();}catch(IllegalArgumentException e){dialog.showProblem(kinds,e.getMessage());}
        });
        Ui.show(d[0],this);
    }
    private void details(Store.Habit h){
        if(!store.metric(h.id()).kind().equals("check")){startActivity(RecordActivity.intent(this,h.id()));return;}
        LocalDate day=LocalDate.now();Store.Entry entry=store.entry(h.id(),day);LinearLayout form=column();EditText note=input(form,S.s(R.string.main_activity_130),S.s(R.string.main_activity_131),entry.note(),1000);
        Dialog[] dialog={null};dialog[0]=formDialog("",S.s(R.string.main_activity_062),form,S.s(R.string.main_activity_132),()->{store.details(h.id(),day,null,note.getText().toString());HabitWidget.update(this);dialog[0].dismiss();render();});Ui.show(dialog[0],this);
    }
    /** Finish a paused stopwatch from the home screen: record its elapsed time like a completed timer, or just close it when under a second. */
    private void saveStopwatchHere(){
        boolean saved=Focus.finishStopwatch(this);android.content.SharedPreferences p=Focus.prefs(this);long id=p.getLong("habit",-1);
        boolean celebrate=p.getBoolean("celebrate",false),sameDay=LocalDate.now().toString().equals(p.getString("day",""));
        Focus.clear(this,!saved);
        if(saved)handleFocus(new Intent().putExtra("focusDone",id).putExtra("focusSameDay",sameDay).putExtra("focusCelebrate",celebrate));else render();
    }
    private void startFocus(Store.Habit h){
        if(!store.metric(h.id()).kind().equals("time"))return;
        if(Focus.exists(this)){startActivity(new Intent(this,FocusActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));return;}
        Store.Metric metric=store.metric(h.id());LinearLayout form=column();
        form.addView(text(S.s(R.string.timer_mode_label),18,INK,true));space(form,12);RadioGroup modes=new RadioGroup(this);
        RadioButton down=Ui.choice(this,S.s(R.string.timer_mode_countdown),S.s(R.string.timer_mode_countdown_desc)),up=Ui.choice(this,S.s(R.string.timer_mode_stopwatch),S.s(R.string.timer_mode_stopwatch_desc));
        modes.addView(down);modes.addView(up);modes.check(down.getId());form.addView(modes);space(form,12);
        LinearLayout minutesBox=column();form.addView(minutesBox);EditText minutes=numeric(minutesBox,S.s(R.string.main_activity_133),S.s(R.string.main_activity_134),Ui.number(metric.target()>0?Math.min(FocusRules.MAX_COUNTDOWN_MINUTES,metric.target()):25));
        TextView modeHint=text(S.s(R.string.main_activity_135),13,MUTED,false);form.addView(modeHint);space(form,14);
        Switch pin=new Switch(this);pin.setText(S.s(R.string.timer_pin_label));pin.setTextColor(INK);pin.setMinHeight(dp(54));pin.setChecked(Focus.pinDefault(this));form.addView(pin);form.addView(text(S.s(R.string.timer_pin_desc),13,MUTED,false));space(form,14);
        modes.setOnCheckedChangeListener((group,id)->{boolean watch=id==up.getId();minutesBox.setVisibility(watch?View.GONE:View.VISIBLE);modeHint.setText(watch?S.s(R.string.timer_mode_stopwatch_hint):S.s(R.string.main_activity_135));});
        form.addView(button(S.s(R.string.main_activity_136),false,()->Ui.show(Ui.sheet(this,"",S.s(R.string.main_activity_137),S.s(R.string.main_activity_138),S.s(R.string.main_activity_139),null),this)));
        Dialog[] dialog={null};dialog[0]=formDialog("",S.s(R.string.main_activity_140),form,S.s(R.string.main_activity_141),()->{if(modes.getCheckedRadioButtonId()==up.getId()){Focus.startStopwatch(this,h.id(),pin.isChecked());}else{double value=Inputs.number(minutes.getText().toString(),S.s(R.string.main_activity_142),1,FocusRules.MAX_COUNTDOWN_MINUTES,true,false);Focus.start(this,h.id(),(int)value,pin.isChecked());}dialog[0].dismiss();startActivity(new Intent(this,FocusActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));});Ui.show(dialog[0],this);
    }
    private Set<LocalDate> achieved(Store.Habit h){Set<LocalDate> days=new HashSet<>();for(Store.Entry e:store.entries(h.id(),h.created(),LocalDate.now()))days.add(e.day());return days;}
    private void slideChart(LinearLayout parent,View chart,int width,int height,boolean latest){
        HorizontalScrollView scroll=new HorizontalScrollView(this);scroll.setHorizontalScrollBarEnabled(true);scroll.setFillViewport(true);chart.setMinimumWidth(Math.max(dp(280),width));scroll.addView(chart,new android.widget.FrameLayout.LayoutParams(Math.max(dp(280),width),dp(height)));parent.addView(scroll,new LinearLayout.LayoutParams(-1,dp(height)));if(latest)scroll.post(()->scroll.fullScroll(View.FOCUS_RIGHT));
    }
    private void history(){
        content.addView(text(S.s(R.string.main_activity_143),20,INK,true));space(content,6);
        sub(content,S.s(R.string.main_activity_144));space(content,14);
        java.util.List<Store.Habit> habits=store.habits();
        if(habits.isEmpty()){sub(content,S.s(R.string.main_activity_145));return;}
        for(Store.Habit h:habits){
            LinearLayout c=card(content);c.setTag("summary_"+h.id());c.addView(text(h.goal(),22,INK,true));space(c,10);
            Set<LocalDate> done=achieved(h);
            sub(c,Rules.summary(Progress.streak(done,store.ticketDays(h.id()),displayedDay),done.size()));space(c,12);
            Progress.Range range=Progress.range(1,displayedDay,h.created(),displayedDay);
            java.util.List<Store.Entry> entries=store.entries(h.id(),range.start(),range.end());
            int eligible=(int)java.time.temporal.ChronoUnit.DAYS.between(range.start().isBefore(h.created())?h.created():range.start(),range.end())+1;
            sub(c,range.start()+" 〜 "+range.end());space(c,12);
            LinearLayout stats=row();metricTile(stats,S.s(R.string.main_activity_146),S.p(R.plurals.main_days,entries.size(),entries.size()));
            metricTile(stats,S.s(R.string.main_activity_147),(eligible<=0?0:Math.round(entries.size()*100f/eligible))+"%");c.addView(stats);
            Store.Metric m=store.metric(h.id());
            if(!m.kind().equals("check")){
                double total=0;int measured=0;
                for(Store.Entry e:entries)if(e.amount()!=null&&e.unit().equals(m.unit())){total+=e.amount();measured++;}
                space(c,10);sub(c,measured==0?S.s(R.string.main_activity_148):S.f(R.string.main_month_total,Ui.number(total)+Ui.unit(m.unit())));
            }
            space(c,14);TextView charts=button(S.s(R.string.main_activity_149),false,()->startActivity(AchievementChartsActivity.intent(this,h.id())));
            charts.setTag("charts_"+h.id());charts.setContentDescription(S.f(R.string.main_view_graphs,h.goal()));c.addView(charts);
        }
    }
    private void chartHistory(Store.Habit h){
        content.addView(text(S.s(R.string.main_activity_150),22,INK,true));space(content,6);
        sub(content,S.s(R.string.main_activity_151));space(content,16);
            LinearLayout c=card(content);c.addView(text(h.goal(),22,INK,true));HistorySelection selected=historySelection(h);space(c,12);historyControls(c,h,selected);Set<LocalDate> daysDone=achieved(h),ticketDays=store.ticketDays(h.id());int streak=Progress.streak(daysDone,ticketDays,displayedDay);
            Progress.Range range=Progress.range(selected.period,selected.anchor,h.created(),displayedDay);LocalDate start=range.start(),end=range.end();space(c,12);
            LinearLayout summary=row();TextView streakText=text(Rules.summary(streak,daysDone.size()),13,MUTED,false);streakText.setSingleLine(true);streakText.setAutoSizeTextTypeUniformWithConfiguration(10,13,1,android.util.TypedValue.COMPLEX_UNIT_SP);summary.addView(streakText,new LinearLayout.LayoutParams(0,-2,1));int remaining=TicketRules.MONTHLY_LIMIT-store.ticketsUsed(h.id(),java.time.YearMonth.from(displayedDay));TextView ticket=infoChip("🎟 "+remaining+"/2  ⓘ",S.s(R.string.main_activity_152),()->ticketInfo(h,start,end));LinearLayout.LayoutParams ticketParams=new LinearLayout.LayoutParams(-2,-2);ticketParams.leftMargin=dp(8);summary.addView(ticket,ticketParams);c.addView(summary);space(c,5);
            space(c,12);int days=(int)java.time.temporal.ChronoUnit.DAYS.between(start,end)+1;sub(c,start+" 〜 "+end);space(c,14);
            java.util.List<Store.Entry> entries=store.entries(h.id(),start,end);Map<LocalDate,Store.Entry> map=new HashMap<>();for(Store.Entry e:entries)map.put(e.day(),e);Store.Metric m=store.metric(h.id());int successes=entries.size(),eligible=0,amounts=0;double total=0,scale=Math.max(1,m.target());
            for(Store.Entry e:entries)if(e.amount()!=null&&e.unit().equals(m.unit())){total+=e.amount();amounts++;scale=Math.max(scale,e.amount());}
            double[] values=new double[days],grassValues=new double[days];boolean[] has=new boolean[days];int[] shades=new int[days];Arrays.fill(grassValues,-1);
            for(int i=0;i<days;i++){LocalDate d=start.plusDays(i);if(!d.isBefore(h.created()))eligible++;Store.Entry e=map.get(d);Double amount=e!=null&&e.unit().equals(m.unit())?e.amount():null;shades[i]=Progress.contribution(m.kind().equals("check"),e!=null,amount,scale,e==null?0:e.level());if(amount!=null)grassValues[i]=amount;
                if(m.kind().equals("check")){has[i]=!d.isBefore(h.created());values[i]=e==null?0:e.level();}else if(amount!=null){has[i]=true;values[i]=amount;}
            }
            LinearLayout stats=row();metricTile(stats,S.s(R.string.main_activity_153),S.p(R.plurals.main_days,successes,successes));metricTile(stats,S.s(R.string.main_activity_147),(eligible==0?0:Math.round(successes*100f/eligible))+"%");c.addView(stats);space(c,18);contributionCalendar(c,h,m,start,end,selected.period);
            space(c,24);c.addView(text(S.s(R.string.main_activity_154),18,INK,true));space(c,8);sub(c,m.kind().equals("check")?S.s(R.string.main_activity_155):S.f(R.string.main_dotted_goal,Ui.unit(m.unit()).trim()));TrendView trend=new TrendView(this,values,has,start,m.kind().equals("check")?S.s(R.string.main_activity_156):Ui.unit(m.unit()).trim(),m.kind().equals("check")?0:m.target());if(selected.period<=1)c.addView(trend,new LinearLayout.LayoutParams(-1,dp(205)));else slideChart(c,trend,dp(80+days*24),205,true);
            if(!m.kind().equals("check")){c.addView(text(amounts==0?S.s(R.string.main_activity_157):S.f(R.string.main_period_total,Ui.number(total)+Ui.unit(m.unit())),19,GREEN,true));}
            if(m.kind().equals("time")){space(c,16);sub(c,S.f(R.string.main_timer_completed,Ui.number(store.focused(h.id(),start,end)/60.0)));}
    }
    private void refreshCatalog(boolean top){
        int y=top?0:((ScrollView)content.getParent()).getScrollY();resumeScrollY=y;
        render();Ui.restoreScroll((ScrollView)content.getParent(),y);
    }
    private void showPageJump(String draft){
        if(reportPages<=1||isFinishing()||(reportPageDialog!=null&&reportPageDialog.isShowing()))return;
        LinearLayout body=column();body.setPadding(dp(24),dp(12),dp(24),0);
        sub(body,S.f(R.string.main_page_prompt,reportPages));
        EditText input=new EditText(this);input.setTag("report_page_input");input.setContentDescription(S.s(R.string.main_activity_158));
        input.setTextSize(18);input.setSingleLine(true);input.setGravity(Gravity.CENTER);
        input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(19)});
        input.setText(draft==null?Long.toString(reportPage+1):draft);input.selectAll();body.addView(input,new LinearLayout.LayoutParams(-1,dp(54)));
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle(S.s(R.string.main_activity_159)).setView(body).setNegativeButton(S.s(R.string.main_activity_160),null).setPositiveButton(S.s(R.string.main_activity_161),null).create();
        reportPageDialog=dialog;reportPageInput=input;
        dialog.setOnDismissListener(d->{reportPageDialog=null;reportPageInput=null;});
        dialog.setOnShowListener(d->{
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
                long requested=ReportCatalog.requestedPage(input.getText().toString(),reportPages);
                if(requested<0){input.setError(S.f(R.string.main_page_range_error,reportPages));return;}
                reportPage=requested;dialog.dismiss();refreshCatalog(true);
            });
            input.requestFocus();dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
        });dialog.show();
    }
    private void addReportPager(LinearLayout parent,ReportCatalog.Page result,String position){
        final int version=renderVersion;
        ReportPagerView pager=new ReportPagerView(this,result.index()+1,result.pages(),
            ()->{if(version!=renderVersion)return;reportPage=Math.max(0,reportPage-1);refreshCatalog(true);},
            ()->{if(version==renderVersion)showPageJump(null);},
            ()->{if(version!=renderVersion)return;reportPage=Math.min(result.pages()-1,reportPage+1);refreshCatalog(true);});
        pager.setTag("report_pager_"+position);parent.addView(pager,new LinearLayout.LayoutParams(-1,-2));
    }
    private Spinner catalogSpinner(LinearLayout parent,String label,String description,List<String> labels,int selected){
        parent.addView(text(label,13,GREEN,true),new LinearLayout.LayoutParams(dp(54),-2));Spinner spinner=new Spinner(this);spinner.setContentDescription(description);
        ArrayAdapter<String> adapter=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,labels);adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);spinner.setSelection(selected);parent.addView(spinner,new LinearLayout.LayoutParams(0,dp(48),1));return spinner;
    }
    private void reviewHub(){
        final int version=renderVersion;
        LinearLayout hub=card(content);hub.setTag("paid_review_hub");hub.addView(text(S.s(R.string.main_activity_162),22,INK,true));space(hub,5);
        sub(hub,S.s(R.string.main_activity_163));space(hub,14);
        List<Store.Habit> habits=store.habits();List<Long> existing=new ArrayList<>();for(Store.Habit h:habits)existing.add(h.id());
        if(reportTask!=0&&!existing.contains(reportTask)){reportTask=0;reportPage=0;}
        ZoneId zone=ZoneId.systemDefault();List<Integer> years,availableMonths;ReportCatalog.Page result;
        try(ReportStore db=new ReportStore(this)){
            years=db.catalogYears(existing,reportTask,zone);
            if(reportYear!=0&&!years.contains(reportYear)){reportYear=0;reportPage=0;}
            availableMonths=db.catalogMonths(existing,reportTask,reportYear,zone);
            if(reportMonth!=0&&!availableMonths.contains(reportMonth)){reportMonth=0;reportPage=0;}
            result=db.catalogPage(existing,reportTask,reportYear,reportMonth,reportPage,zone);
        }
        reportPage=result.index();reportPages=result.pages();
        LinearLayout taskBox=row(),yearBox=row(),monthBox=row();hub.addView(taskBox);space(hub,4);hub.addView(yearBox);space(hub,4);hub.addView(monthBox);
        List<Long> taskIds=new ArrayList<>();List<String> taskLabels=new ArrayList<>();taskIds.add(0L);taskLabels.add(S.s(R.string.main_activity_164));
        for(Store.Habit h:habits){taskIds.add(h.id());taskLabels.add(h.goal());}
        Spinner tasks=catalogSpinner(taskBox,S.s(R.string.main_activity_165),S.s(R.string.main_activity_166),taskLabels,taskIds.indexOf(reportTask));
        List<Integer> yearKeys=new ArrayList<>();List<String> yearLabels=new ArrayList<>();yearKeys.add(0);yearLabels.add(S.s(R.string.main_activity_167));
        for(int year:years){yearKeys.add(year);yearLabels.add(year==-1?S.s(R.string.main_activity_168):S.f(R.string.main_year_label,year));}
        Spinner yearChoice=catalogSpinner(yearBox,S.s(R.string.main_activity_169),S.s(R.string.main_activity_170),yearLabels,yearKeys.indexOf(reportYear));yearChoice.setEnabled(!years.isEmpty());
        List<Integer> monthKeys=new ArrayList<>();List<String> months=new ArrayList<>();monthKeys.add(0);
        months.add(reportYear==-1?S.s(R.string.main_activity_171):reportYear>0?(availableMonths.isEmpty()?S.s(R.string.main_activity_172):S.s(R.string.main_activity_173)):S.s(R.string.main_activity_174));
        for(int month:availableMonths){monthKeys.add(month);months.add(java.time.Month.of(month).getDisplayName(java.time.format.TextStyle.FULL,S.locale()));}
        Spinner monthChoice=catalogSpinner(monthBox,S.s(R.string.main_activity_175),S.s(R.string.main_activity_176),months,monthKeys.indexOf(reportMonth));boolean monthsEnabled=reportYear>0&&!availableMonths.isEmpty();monthChoice.setEnabled(monthsEnabled);monthChoice.setAlpha(monthsEnabled?1f:.5f);
        tasks.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){public void onNothingSelected(AdapterView<?> p){}public void onItemSelected(AdapterView<?> p,View v,int at,long id){if(version!=renderVersion)return;long next=taskIds.get(at);if(reportTask!=next){reportTask=next;reportPage=0;refreshCatalog(true);}}});
        yearChoice.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){public void onNothingSelected(AdapterView<?> p){}public void onItemSelected(AdapterView<?> p,View v,int at,long id){if(version!=renderVersion)return;int next=yearKeys.get(at);if(reportYear!=next){reportYear=next;reportMonth=0;reportPage=0;refreshCatalog(true);}}});
        monthChoice.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){public void onNothingSelected(AdapterView<?> p){}public void onItemSelected(AdapterView<?> p,View v,int at,long id){if(version!=renderVersion)return;int next=monthKeys.get(at);if(reportMonth!=next){reportMonth=next;reportPage=0;refreshCatalog(true);}}});
        space(hub,8);
        if(result.total()==0){
            sub(hub,reportTask==0&&reportYear==0?S.s(R.string.main_activity_177):S.s(R.string.main_activity_178));
            space(hub,6);sub(hub,S.s(R.string.main_activity_179));
        }else{
            sub(hub,S.p(R.plurals.main_review_total,result.total(),result.total())+(result.pages()>1?S.f(R.string.main_review_range,result.first(),result.last()):""));space(hub,8);
            if(result.pages()>1){addReportPager(hub,result,"top");space(hub,12);}
            for(ReportCatalog.Entry entry:result.entries()){
                LinearLayout item=row();item.setTag("saved_review_"+entry.id());item.setPadding(dp(12),dp(12),dp(12),dp(12));item.setBackground(shape(PALE,14));item.setMinimumHeight(dp(74));
                LinearLayout labels=column();labels.addView(text(entry.goal(),17,INK,true));space(labels,5);labels.addView(text(ReportCatalog.generated(entry.completedAt(),zone),12,MUTED,false));
                item.addView(labels,new LinearLayout.LayoutParams(0,-2,1));TextView read=text(S.s(R.string.main_activity_180),16,GREEN,true);LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-2,-2);rp.leftMargin=dp(8);item.addView(read,rp);
                item.setContentDescription(S.f(R.string.main_review_read_desc,entry.goal(),ReportCatalog.generated(entry.completedAt(),zone)));item.setFocusable(true);item.setClickable(true);
                item.setOnClickListener(v->startActivity(ReportActivity.intent(this,entry.habit(),entry.id())));hub.addView(item,new LinearLayout.LayoutParams(-1,-2));space(hub,8);
            }
            if(result.pages()>1){space(hub,4);addReportPager(hub,result,"bottom");}
        }
        if(reportTask!=0||reportYear!=0||reportMonth!=0||reportPage!=0){space(hub,8);hub.addView(button(S.s(R.string.main_activity_181),false,()->{reportTask=0;reportYear=0;reportMonth=0;reportPage=0;refreshCatalog(true);}));}
        space(hub,10);hub.addView(button(S.s(R.string.main_activity_182),false,()->{
            if(habits.isEmpty()){Toast.makeText(this,S.s(R.string.main_activity_183),Toast.LENGTH_SHORT).show();return;}
            if(reportTask!=0){openReport(reportTask);return;}
            if(habits.size()==1){openReport(habits.get(0).id());return;}
            String[] names=new String[habits.size()];for(int at=0;at<names.length;at++)names[at]=habits.get(at).goal();
            new AlertDialog.Builder(this).setTitle(S.s(R.string.main_activity_184)).setItems(names,(d,at)->openReport(habits.get(at).id())).setNegativeButton(S.s(R.string.main_activity_185),null).show();
        }));space(hub,8);hub.addView(button(S.s(R.string.main_activity_186),false,this::openReportSettings));
    }

    private HistorySelection historySelection(Store.Habit habit){
        HistorySelection selected=historySelections.get(habit.id());if(selected!=null)return selected;
        SharedPreferences prefs=getSharedPreferences("routia_history",MODE_PRIVATE);
        int period=prefs.getInt("period_"+habit.id(),1);if(period<0||period>2)period=1;
        LocalDate anchor=LocalDate.now();
        try{anchor=LocalDate.parse(prefs.getString("anchor_"+habit.id(),anchor.toString()));}catch(java.time.DateTimeException ignored){}
        if(anchor.isAfter(LocalDate.now()))anchor=LocalDate.now();
        selected=new HistorySelection(period,anchor);historySelections.put(habit.id(),selected);return selected;
    }
    private void historyChanged(Store.Habit habit,HistorySelection selected){
        getSharedPreferences("routia_history",MODE_PRIVATE).edit().putInt("period_"+habit.id(),selected.period).putString("anchor_"+habit.id(),selected.anchor.toString()).apply();
        int y=content.getParent() instanceof ScrollView?((ScrollView)content.getParent()).getScrollY():0;
        render();if(content.getParent() instanceof ScrollView){ScrollView sc=(ScrollView)content.getParent();Ui.restoreScroll(sc,y);}
    }
    private void historyControls(LinearLayout parent,Store.Habit habit,HistorySelection selected){
        TextView label=text(S.s(R.string.main_activity_187),13,GREEN,true);parent.addView(label);
        Spinner spinner=new Spinner(this);spinner.setContentDescription(S.f(R.string.main_display_period,habit.goal()));
        spinner.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{S.s(R.string.main_activity_188),S.s(R.string.main_activity_189),S.s(R.string.main_activity_190)}));spinner.setSelection(selected.period);
        parent.addView(spinner,new LinearLayout.LayoutParams(-1,dp(48)));
        spinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){
            public void onNothingSelected(AdapterView<?> p){}
            public void onItemSelected(AdapterView<?> p,View v,int at,long id){if(selected.period!=at){selected.period=at;historyChanged(habit,selected);}}
        });
        Progress.Range range=Progress.range(selected.period,selected.anchor,habit.created(),displayedDay);
        String unit=new String[]{S.s(R.string.main_activity_191),S.s(R.string.main_activity_192),S.s(R.string.main_activity_193)}[selected.period];LinearLayout arrows=row();
        TextView previous=button(S.f(R.string.main_previous_unit,unit),false,()->{
            selected.anchor=selected.period==0?selected.anchor.minusWeeks(1):selected.period==1?selected.anchor.minusMonths(1):selected.anchor.minusYears(1);
            historyChanged(habit,selected);
        });previous.setContentDescription(S.f(R.string.main_previous_unit_desc,unit,habit.goal()));previous.setEnabled(range.start().isAfter(habit.created()));previous.setAlpha(previous.isEnabled()?1:.4f);arrows.addView(previous,new LinearLayout.LayoutParams(0,-2,1));
        TextView next=button(S.f(R.string.main_next_unit,unit),false,()->{
            selected.anchor=selected.period==0?selected.anchor.plusWeeks(1):selected.period==1?selected.anchor.plusMonths(1):selected.anchor.plusYears(1);
            historyChanged(habit,selected);
        });next.setContentDescription(S.f(R.string.main_next_unit_desc,unit,habit.goal()));next.setEnabled(range.end().isBefore(displayedDay));next.setAlpha(next.isEnabled()?1:.4f);
        LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(0,-2,1);params.leftMargin=dp(10);arrows.addView(next,params);parent.addView(arrows);space(parent,8);
    }
    void openReport(long habit){startActivity(ReportActivity.intent(this,habit));}
    private void openReportSettings(){startActivity(ReportSettingsActivity.intent(this));}
    private void contributionCalendar(LinearLayout parent,Store.Habit h,Store.Metric metric,LocalDate selectedStart,LocalDate end,int period){
        boolean check=metric.kind().equals("check");Progress.Range bounds=Progress.calendarBounds(period,new Progress.Range(selectedStart,end));LocalDate calendarStart=bounds.start(),calendarEnd=bounds.end();int count=(int)java.time.temporal.ChronoUnit.DAYS.between(calendarStart,calendarEnd)+1;int[] shades=new int[count];double[] amounts=new double[count];Arrays.fill(amounts,-1);
        Set<LocalDate> frozen=store.ticketDays(h.id());Map<LocalDate,Store.Entry> records=new HashMap<>();double scale=Math.max(1,metric.target());for(Store.Entry e:store.entries(h.id(),selectedStart,end)){records.put(e.day(),e);if(e.amount()!=null&&e.unit().equals(metric.unit()))scale=Math.max(scale,e.amount());}
        for(int index=0;index<count;index++){LocalDate day=calendarStart.plusDays(index);if(day.isBefore(h.created())||day.isAfter(end)){shades[index]=-1;continue;}Store.Entry e=records.get(day);Double amount=e!=null&&e.unit().equals(metric.unit())?e.amount():null;shades[index]=e==null&&frozen.contains(day)?GrassView.TICKET:Progress.contribution(check,e!=null,amount,scale,e==null?0:e.level());if(amount!=null)amounts[index]=amount;}
        LinearLayout calendarHead=row();calendarHead.addView(text(S.s(R.string.main_activity_194),19,INK,true),new LinearLayout.LayoutParams(0,-2,1));calendarHead.addView(infoChip(S.s(R.string.main_activity_195),S.s(R.string.main_activity_196),()->progressHelp(check)));parent.addView(calendarHead);space(parent,8);String heading=period==1?calendarStart.format(DateTimeFormatter.ofPattern(S.s(R.string.main_activity_197),S.locale())):period==2?S.f(R.string.main_year_label,calendarStart.getYear()):calendarStart+" 〜 "+calendarEnd;parent.addView(text(heading,16,GREEN,true));space(parent,8);
        GrassView grass = new GrassView(this, calendarStart, calendarEnd, shades, amounts, !check, metric.unit());
        grass.dayStatus = day -> {
            if (day.isAfter(end)) return S.s(R.string.main_activity_198);
            if (day.isBefore(h.created())) return S.s(R.string.main_activity_199);
            Store.Entry entry = records.get(day);
            if (entry == null) return frozen.contains(day) ? S.s(R.string.main_activity_200) : S.s(R.string.main_activity_201);
            return Rules.grade(entry.level()) + (entry.amount() == null ? "" : S.s(R.string.main_amount_sep) + Ui.number(entry.amount()) + entry.unit());
        };
        grass.onDayClick=day->{Store.Entry e=store.entry(h.id(),day);String body=day.isAfter(end)?S.s(R.string.main_activity_202):day.isBefore(h.created())?S.s(R.string.main_activity_203):e.level()==0?(frozen.contains(day)?S.s(R.string.main_activity_204):S.s(R.string.main_activity_205)):Rules.grade(e.level())+(e.amount()!=null?"\n"+Ui.number(e.amount())+Ui.unit(e.unit()):"")+(e.note().isEmpty()?"":"\n\n"+e.note());Ui.show(Ui.sheet(this,h.goal(),day.toString(),body,S.s(R.string.main_activity_206),null),this);};
        if(period<=1){int cell=Math.max(32,Math.min(48,(int)((getResources().getDisplayMetrics().widthPixels-dp(84))/getResources().getDisplayMetrics().density/7)));grass.compact(period==0?1:2,cell);parent.addView(grass,new LinearLayout.LayoutParams(grass.width(),grass.height()));}
        else{LinearLayout grid=row();int gridHeight=grass.height();grid.addView(new GrassView.WeekLabels(this),new LinearLayout.LayoutParams(dp(24),gridHeight));HorizontalScrollView scroll=new HorizontalScrollView(this);scroll.setFillViewport(true);scroll.setHorizontalScrollBarEnabled(true);grass.setMinimumWidth(grass.width());scroll.addView(grass,new android.widget.FrameLayout.LayoutParams(grass.width(),gridHeight));grid.addView(scroll,new LinearLayout.LayoutParams(0,gridHeight,1));parent.addView(grid);scroll.post(()->scroll.fullScroll(View.FOCUS_RIGHT));}
        int[] calendarColors=GrassView.palette(this);space(parent,12);LinearLayout legend=row();View empty=new View(this);empty.setBackground(shape(calendarColors[0],3));legend.addView(empty,new LinearLayout.LayoutParams(dp(12),dp(12)));legend.addView(text(S.s(R.string.main_activity_207),11,MUTED,false));int[] colors=check?new int[]{calendarColors[1],calendarColors[2],calendarColors[4]}:Arrays.copyOfRange(calendarColors,1,5);String[] labels={S.s(R.string.main_activity_208),S.s(R.string.main_activity_209),S.s(R.string.main_activity_210)};for(int at=0;at<colors.length;at++){View square=new View(this);square.setBackground(shape(colors[at],3));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(12),dp(12));lp.rightMargin=dp(3);legend.addView(square,lp);if(check)legend.addView(text(labels[at],11,MUTED,false));}if(!check)legend.addView(text(S.s(R.string.main_activity_211),11,MUTED,false));parent.addView(legend);space(parent,8);LinearLayout ticketLegend=row();View ticketSquare=new View(this);ticketSquare.setBackground(shape(calendarColors[GrassView.TICKET],3));ticketLegend.addView(ticketSquare,new LinearLayout.LayoutParams(dp(12),dp(12)));ticketLegend.addView(text(S.s(R.string.main_activity_212),11,MUTED,false));parent.addView(ticketLegend);space(parent,10);
        if(period==2)sub(parent,S.s(R.string.main_activity_213));
    }
    private TextView infoChip(String title,String description,Runnable action){
        TextView chip=button(title,false,action);chip.setTextSize(13);chip.setMinHeight(dp(44));chip.setPadding(dp(10),dp(7),dp(10),dp(7));chip.setContentDescription(description);return chip;
    }
    private void ticketInfo(Store.Habit h,LocalDate start,LocalDate end){
        Set<LocalDate> done=achieved(h),usedDays=store.ticketDays(h.id());LocalDate first=done.stream().min(LocalDate::compareTo).orElse(null);
        int remaining=TicketRules.MONTHLY_LIMIT-store.ticketsUsed(h.id(),java.time.YearMonth.from(LocalDate.now()));
        long used=usedDays.stream().filter(day->!day.isBefore(start)&&!day.isAfter(end)).count();
        String status=first==null?S.s(R.string.main_activity_214):first.equals(LocalDate.now())?S.s(R.string.main_activity_215):S.f(R.string.main_ticket_available_since,first.format(DateTimeFormatter.ofPattern("M/d")));
        String body=S.f(R.string.main_ticket_body,remaining,used,status);
        Ui.show(Ui.sheet(this,h.goal(),S.s(R.string.main_activity_216),body,S.s(R.string.main_activity_139),null),this);
    }
    private void progressHelp(boolean check){
        String body=S.f(R.string.main_chart_help,check?S.s(R.string.main_activity_217):S.s(R.string.main_activity_218),check?S.s(R.string.main_activity_219):S.s(R.string.main_activity_220));
        Ui.show(Ui.sheet(this,"",S.s(R.string.main_activity_221),body,S.s(R.string.main_activity_139),null),this);
    }
    private void widgetColors(){backgroundColors(true);}
    private void backgroundColors(boolean widget){
        LinearLayout form=column();sub(form,widget?S.s(R.string.main_activity_222):S.s(R.string.main_activity_223));space(form,14);FrameLayout preview=new FrameLayout(this);preview.setTag(widget?"widgetColorPreview":"appColorPreview");form.addView(preview,new LinearLayout.LayoutParams(-1,-2));space(form,18);
        int[] chosen={widget?WidgetColors.selected(this):AppColors.selected(this)};RadioButton[] cards=new RadioButton[WidgetColors.COLORS.length];RadioButton[] system={null};Runnable[] refresh={null};
        refresh[0]=()->{preview.removeAllViews();preview.addView(widget?WidgetColors.preview(this,chosen[0]):AppColors.preview(this,chosen[0]));preview.setContentDescription((widget?S.s(R.string.main_activity_224):S.s(R.string.main_activity_225))+AppColors.name(chosen[0]));for(int at=0;at<cards.length;at++)if(cards[at]!=null){boolean active=at==chosen[0];cards[at].setChecked(active);android.graphics.drawable.GradientDrawable bg=shape(active?PALE:Color.WHITE,12);bg.setStroke(dp(active?2:1),active?GREEN:Ui.surface(this,0xffC7D3C8));cards[at].setBackground(bg);}if(system[0]!=null){system[0].setChecked(chosen[0]<0);android.graphics.drawable.GradientDrawable bg=shape(chosen[0]<0?PALE:Color.WHITE,12);bg.setStroke(dp(chosen[0]<0?2:1),chosen[0]<0?GREEN:Ui.surface(this,0xffC7D3C8));system[0].setBackground(bg);}};
        if(!widget){system[0]=Ui.choice(this,S.s(R.string.main_activity_226),S.s(R.string.main_activity_227));system[0].setContentDescription(S.s(R.string.main_activity_228));system[0].setOnClickListener(v->{chosen[0]=-1;refresh[0].run();});form.addView(system[0]);space(form,12);}
        for(int row=0;row<(WidgetColors.COLORS.length+2)/3;row++){LinearLayout options=row();for(int col=0;col<3;col++){int index=row*3+col;if(index>=WidgetColors.COLORS.length){options.addView(new View(this),new LinearLayout.LayoutParams(0,dp(88),1));continue;}RadioButton card=new RadioButton(this);card.setText(WidgetColors.names()[index]);card.setContentDescription((widget?S.s(R.string.main_activity_229):S.s(R.string.main_activity_230))+WidgetColors.names()[index]);card.setTextSize(13);card.setTextColor(INK);card.setGravity(Gravity.CENTER);card.setSingleLine(false);card.setMaxLines(2);card.setButtonDrawable((android.graphics.drawable.Drawable)null);card.setPadding(dp(4),dp(9),dp(4),dp(7));card.setCompoundDrawablePadding(dp(5));android.graphics.drawable.GradientDrawable swatch=Ui.fixedBg(this,WidgetColors.COLORS[index],28);swatch.setStroke(dp(1),0xff91A69A);swatch.setBounds(0,0,dp(26),dp(26));card.setCompoundDrawables(null,swatch,null,null);if(Build.VERSION.SDK_INT>=29)card.setForceDarkAllowed(false);card.setOnClickListener(v->{chosen[0]=index;refresh[0].run();});cards[index]=card;LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(88),1);if(col>0)p.leftMargin=dp(8);options.addView(card,p);}form.addView(options);space(form,10);}
        refresh[0].run();Dialog[] dialog={null};dialog[0]=formDialog("",widget?S.s(R.string.main_activity_231):S.s(R.string.main_activity_232),form,S.s(R.string.main_activity_233),()->{if(widget)WidgetColors.save(this,chosen[0]);else AppColors.save(this,chosen[0]);dialog[0].dismiss();if(widget)render();else recreate();Toast.makeText(this,S.s(R.string.main_activity_234),Toast.LENGTH_SHORT).show();});Ui.show(dialog[0],this);
    }
    private String versionLabel(){try{return S.f(R.string.main_version_label,getPackageManager().getPackageInfo(getPackageName(),0).versionName);}catch(android.content.pm.PackageManager.NameNotFoundException e){return S.s(R.string.main_activity_235);}}
    private void metricTile(LinearLayout row,String label,String value){LinearLayout l=column();l.addView(text(value,17,GREEN,true));l.addView(text(label,11,MUTED,false));row.addView(l,new LinearLayout.LayoutParams(0,-2,1));}
    private void settingSwitch(LinearLayout l,String title,String key,boolean initial){Switch s=new Switch(this);s.setText(title);s.setTextColor(INK);s.setMinHeight(dp(54));s.setChecked(Feedback.prefs(this).getBoolean(key,initial));s.setOnCheckedChangeListener((v,on)->Feedback.prefs(this).edit().putBoolean(key,on).apply());l.addView(s);}
    private List<Store.Habit> selectedReportHabits(){
        List<Store.Habit> selected=new ArrayList<>();for(Store.Habit h:store.habits())if(ReportSettings.habitEnabled(this,h.id()))selected.add(h);return selected;
    }
    private void refreshReviewFeature(){if(reviewFeatureRefresh!=null)reviewFeatureRefresh.run();}
    private void reviewFeatureControls(LinearLayout parent){
        Switch master=new Switch(this);master.setTag("review_feature_switch");master.setText(S.s(R.string.main_activity_236));master.setTextSize(16);master.setTextColor(INK);master.setMinHeight(dp(56));SensitiveActions.protect(master);parent.addView(master);
        TextView status=text("",13,MUTED,false);status.setTag("review_feature_status");status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);parent.addView(status);space(parent,10);
        boolean[] updating={false};
        Runnable sync=()->{boolean on=ReportSettings.featureEnabled(this);updating[0]=true;master.setChecked(on);updating[0]=false;status.setText(on?S.s(R.string.main_activity_237):S.s(R.string.main_activity_238));};
        reviewFeatureRefresh=sync;sync.run();
        master.setOnCheckedChangeListener((v,on)->{
            if(updating[0])return;
            if(!on){try{ReportSettings.setFeatureEnabled(this,false);}catch(RuntimeException e){Toast.makeText(this,S.s(R.string.main_activity_239),Toast.LENGTH_LONG).show();}refreshReviewFeature();return;}
            updating[0]=true;master.setChecked(false);updating[0]=false;
            if(reviewFeatureDialog!=null&&reviewFeatureDialog.isShowing())return;
            ReportBudget.Options approved=ReportSettings.options(this);List<Store.Habit> targets=selectedReportHabits();List<String> names=new ArrayList<>();for(Store.Habit h:targets)names.add(h.goal());
            reviewFeatureDialog=ReportConsent.enable(this,approved,names,()->{
                synchronized(ReportSettings.class){
                if(!approved.equals(ReportSettings.options(this))||!targets.equals(selectedReportHabits())){Toast.makeText(this,S.s(R.string.main_activity_240),Toast.LENGTH_LONG).show();refreshReviewFeature();return;}
                try{ReportSettings.setFeatureEnabled(this,true);}catch(RuntimeException e){Toast.makeText(this,S.s(R.string.main_activity_241),Toast.LENGTH_LONG).show();}refreshReviewFeature();
                }
            });
            reviewFeatureDialog.setOnDismissListener(d->{reviewFeatureDialog=null;refreshReviewFeature();});
        });
    }
    private void chooseLanguage(){
        LinearLayout form=column();
        RadioGroup group=new RadioGroup(this);String current=AppLanguage.choice(this);
        for(String choice:AppLanguage.choices()){RadioButton option=Ui.choice(this,AppLanguage.label(choice),"");option.setTag(choice);group.addView(option);if(choice.equals(current))group.check(option.getId());}
        form.addView(group);Dialog[] dialog={null};
        dialog[0]=formDialog("LANGUAGE",S.s(R.string.language_title),form,S.s(R.string.language_apply),()->{RadioButton picked=group.findViewById(group.getCheckedRadioButtonId());dialog[0].dismiss();if(picked!=null)AppLanguage.set(this,(String)picked.getTag());});
        Ui.show(dialog[0],this);
    }
    private void settings(){
        header("MAKE IT YOURS",S.s(R.string.main_activity_242),S.s(R.string.main_activity_243));
        LinearLayout appearance=card(content);appearance.addView(text(S.s(R.string.main_activity_244),20,INK,true));space(appearance,14);appearance.addView(button(S.f(R.string.main_app_bg_button,AppColors.name(AppColors.selected(this))),false,()->backgroundColors(false)));
        LinearLayout language=card(content);language.addView(text(S.s(R.string.language_card_title),20,INK,true));space(language,14);language.addView(button(S.f(R.string.language_button,AppLanguage.label(AppLanguage.choice(this))),false,this::chooseLanguage));
        LinearLayout notification=card(content);notification.addView(text(S.s(R.string.main_activity_245),20,INK,true));space(notification,12);int reminderCount=Reminders.times(this).length;notification.addView(text(reminderCount==0?S.s(R.string.main_activity_246):S.p(R.plurals.main_times_per_day,reminderCount,reminderCount),21,GREEN,true));space(notification,6);sub(notification,Reminders.timesLabel(this));space(notification,10);sub(notification,S.s(R.string.main_activity_247));space(notification,18);notification.addView(button(S.s(R.string.main_activity_248),true,this::notificationTimes));space(notification,12);
        if(Reminders.allowed(this)){
            if(reminderCount>0&&Reminders.channelBlocked(this)){
                sub(notification,S.s(R.string.main_activity_249));space(notification,8);
            }
            notification.addView(button(S.s(R.string.main_activity_250),false,this::openReminderChannelSettings));
        }else notification.addView(button(S.s(R.string.main_activity_251),false,this::notificationPermission));
        space(notification,14);sub(notification,Reminders.exact(this)?S.s(R.string.main_activity_252):S.s(R.string.main_activity_253));
        if(Build.VERSION.SDK_INT>=31&&!Reminders.exact(this)){space(notification,12);notification.addView(button(S.s(R.string.main_activity_254),false,()->{try{startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,Uri.parse("package:"+getPackageName())));}catch(ActivityNotFoundException e){Toast.makeText(this,S.s(R.string.main_activity_255),Toast.LENGTH_LONG).show();}}));}
        LinearLayout feedback=card(content);feedback.addView(text(S.s(R.string.main_activity_256),20,INK,true));settingSwitch(feedback,S.s(R.string.main_activity_257),"haptics",true);settingSwitch(feedback,S.s(R.string.main_activity_258),"sound",false);sub(feedback,S.s(R.string.main_activity_259));
        LinearLayout analysis=card(content);analysis.addView(text(S.s(R.string.main_activity_162),20,INK,true));space(analysis,10);
        sub(analysis,S.s(R.string.main_activity_260));
        space(analysis,12);reviewFeatureControls(analysis);ReportBudget.Options reportOptions=ReportSettings.options(this);
        long reportTargets=store.habits().stream().filter(h->ReportSettings.habitEnabled(this,h.id())).count();
        sub(analysis,S.f(R.string.main_review_summary,reportTargets,ReportBudget.model(reportOptions.model()).label(),reportOptions.limitYen(),reportOptions.monthlyYen()));
        String priceNotice=ReportBudget.priceNotice(LocalDate.now());if(priceNotice!=null){space(analysis,10);analysis.addView(text(priceNotice,13,Ui.RED,true));}
        space(analysis,14);analysis.addView(button(S.s(R.string.main_activity_186),true,()->openReportSettings()));
        space(analysis,8);sub(analysis,S.s(R.string.main_activity_261));
        LinearLayout learn=card(content);learn.addView(text(S.s(R.string.main_activity_262),20,INK,true));space(learn,12);for(int i=0;i<Learn.tips().length;i++){final int at=i;learn.addView(button(Learn.tips()[i][0],false,()->Learn.show(this,at)));space(learn,7);}
        LinearLayout widget=card(content);widget.addView(text(S.s(R.string.main_activity_263),20,INK,true));space(widget,10);sub(widget,S.s(R.string.main_activity_264));space(widget,18);widget.addView(button(S.f(R.string.main_widget_bg_button,WidgetColors.names()[WidgetColors.selected(this)]),false,this::widgetColors));space(widget,12);widget.addView(button(S.s(R.string.main_activity_265),false,()->WidgetSetup.show(this)));space(widget,12);widget.addView(button(S.s(R.string.main_activity_266),false,()->WidgetSetup.showProgress(this)));
        dataTransfer.addSettings(content);
        LinearLayout about=card(content);about.addView(text(versionLabel(),18,INK,true));space(about,12);about.addView(button(S.s(R.string.main_activity_004),false,()->Mascot.intro(this)));space(about,10);sub(about,S.s(R.string.main_activity_267));
    }
    @Override protected void onActivityResult(int requestCode,int resultCode,Intent data) {
        super.onActivityResult(requestCode,resultCode,data);
        dataTransfer.onActivityResult(requestCode,resultCode,data);
    }

    private void notificationTimes(){showReminderTimes(Reminders.times(this),0,null,-1);}
    private void showReminderTimes(int[] draft,int scrollY,Bundle pickerState,int pickerSlot){
        if(reminderDialog!=null&&reminderDialog.isShowing())return;reminderDraft=draft.clone();
        LinearLayout form=column();sub(form,S.s(R.string.main_activity_268));space(form,16);
        form.addView(text(S.s(R.string.main_activity_269),16,INK,true));space(form,8);Spinner count=new Spinner(this);count.setTag("reminder_count");count.setContentDescription(S.s(R.string.main_activity_270));count.setMinimumHeight(dp(52));
        String[] labels=new String[ReminderTimes.MAX+1];for(int n=0;n<labels.length;n++)labels[n]=n==0?S.s(R.string.main_activity_271):S.f(R.string.main_count_per_day,n);
        ArrayAdapter<String> adapter=new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,labels);count.setAdapter(adapter);count.setSelection(reminderDraft.length);form.addView(count,new LinearLayout.LayoutParams(-1,-2));space(form,16);
        LinearLayout slots=column();form.addView(slots);
        reminderRowsRefresh=()->{if(reminderDialog!=null){reminderDialog.problem=null;reminderDialog.problemField=null;reminderDialog.refreshNotice();}slots.removeAllViews();if(reminderDraft.length==0){sub(slots,S.s(R.string.main_activity_272));space(slots,16);return;}for(int at=0;at<reminderDraft.length;at++){final int index=at;TextView time=button(S.f(R.string.reminder_time_edit,at+1,ReminderTimes.format(reminderDraft[at])),false,()->showReminderTimePicker(index,null));time.setTag("reminder_time_"+at);slots.addView(time);space(slots,10);}};
        reminderRowsRefresh.run();count.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){public void onNothingSelected(android.widget.AdapterView<?> p){}public void onItemSelected(android.widget.AdapterView<?> p,View v,int position,long id){if(reminderDraft==null||position==reminderDraft.length)return;reminderDraft=ReminderTimes.resize(reminderDraft,position);reminderRowsRefresh.run();}});
        space(form,8);sub(form,S.s(R.string.main_activity_273));space(form,12);form.addView(button(S.s(R.string.main_activity_274),false,()->{reminderDraft=ReminderTimes.defaults();count.setSelection(reminderDraft.length);reminderRowsRefresh.run();}));space(form,16);sub(form,S.s(R.string.main_activity_275));
        reminderDialog=(Ui.FormDialog)formDialog("",S.s(R.string.main_activity_276),form,S.s(R.string.main_activity_277),()->{Reminders.saveTimes(this,reminderDraft);reminderDialog.dismiss();render();Toast.makeText(this,S.s(R.string.main_activity_278),Toast.LENGTH_LONG).show();});
        reminderDialog.desiredHeight=Math.min((int)(getResources().getDisplayMetrics().heightPixels*.90),dp(760));
        reminderDialog.setOnDismissListener(d->{if(reminderTimePicker!=null)reminderTimePicker.dismiss();reminderDialog=null;reminderDraft=null;reminderRowsRefresh=null;});
        Ui.show(reminderDialog,this);Ui.restoreScroll(reminderDialog.formScroll,scrollY);
        if(pickerState!=null&&pickerSlot>=0&&pickerSlot<reminderDraft.length)reminderDialog.getWindow().getDecorView().post(()->showReminderTimePicker(pickerSlot,pickerState));
    }
    private void showReminderTimePicker(int index,Bundle state){
        if(reminderDialog==null||!reminderDialog.isShowing()||index<0||index>=reminderDraft.length)return;
        reminderPickerSlot=index;TimePickerDialog picker=new TimePickerDialog(this,(v,hour,minute)->{if(reminderDraft!=null&&index<reminderDraft.length){reminderDraft[index]=hour*60+minute;reminderRowsRefresh.run();}},reminderDraft[index]/60,reminderDraft[index]%60,true);
        reminderTimePicker=picker;picker.setTitle(S.f(R.string.main_reminder_picker_title,index+1));picker.setOnDismissListener(d->{if(reminderTimePicker==picker){reminderTimePicker=null;reminderPickerSlot=-1;}});picker.show();if(state!=null)picker.onRestoreInstanceState(state);
    }
    private void openReminderChannelSettings(){
        try{startActivity(Reminders.channelSettings(this));}
        catch(ActivityNotFoundException e){notificationPermission();}
    }
    private void notificationPermission(){if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED&&!Feedback.prefs(this).getBoolean("notificationAsked",false)){Feedback.prefs(this).edit().putBoolean("notificationAsked",true).apply();requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},200);return;}try{startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,getPackageName()));}catch(ActivityNotFoundException e){startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName())));}}
}

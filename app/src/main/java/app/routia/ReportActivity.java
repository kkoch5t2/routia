package app.routia;

import android.app.*;
import android.content.*;
import android.graphics.Color;
import android.net.Uri;
import android.os.*;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.time.*;
import java.util.*;
import org.json.*;

/** Four short, separately readable tabs. No generated HTML, scripts, or remote imagery. */
public final class ReportActivity extends ReportScreenActivity {
    private static final int TITLE_SP=18, BODY_SP=16, LABEL_SP=13;
    private Store store;private Store.Habit habit;private ReportStore reports;
    private LinearLayout root,body,tabs;private ScrollView scroll;private int tab;
    private long selected=-1;private String renderState="";
    private JSONObject facts,result;
    AlertDialog consentDialog;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Runnable poll=new Runnable(){public void run(){if(reports!=null){ReportStore.Item item=selected<0?null:reports.item(selected);String state=item==null?"":item.state();if(!renderState.equals(state))render();}handler.postDelayed(this,1500);}};
    static Intent intent(Context c,long habit){return new Intent(c,ReportActivity.class).putExtra("habit",habit);}
    static Intent intent(Context c,long habit,long report){return intent(c,habit).putExtra("report",report);}
    private void selectRequested(Intent intent){
        long id=intent.getLongExtra("report",-1);ReportStore.Item item=id<0?null:reports.item(id);
        if(item!=null&&item.habit()==habit.id())selected=id;
    }
    private int restoreY=-1;
    @Override public void onCreate(Bundle state){
        super.onCreate(state);store=Store.get(this);habit=store.habit(getIntent().getLongExtra("habit",-1));
        if(habit==null){finish();return;}
        reports=new ReportStore(this);ReportRunner.initialize(this);
        if(state!=null){tab=state.getInt("tab");selected=state.getLong("report",-1);restoreY=state.getInt("scroll");}
        if(state==null)selectRequested(getIntent());
        if(selected<0&&!reports.all(habit.id()).isEmpty())selected=reports.all(habit.id()).get(0).id();
        root=screenRoot();render();
    }
    @Override public void onNewIntent(Intent intent){
        super.onNewIntent(intent);setIntent(intent);
        long id=intent.getLongExtra("habit",-1);
        if(habit!=null&&habit.id()==id){
            if(intent.hasExtra("report")){selectRequested(intent);tab=0;restoreY=0;render();}
            return;
        }
        habit=store.habit(id);if(habit==null){finish();return;}selected=-1;tab=0;restoreY=0;
        if(!reports.all(id).isEmpty())selected=reports.all(id).get(0).id();selectRequested(intent);render();
    }
    @Override public void onSaveInstanceState(Bundle state){
        super.onSaveInstanceState(state);state.putInt("tab",tab);state.putLong("report",selected);state.putInt("scroll",scroll==null?0:scroll.getScrollY());
    }
    @Override public void onResume(){
        super.onResume();if(reports==null)return;
        int y=restoreY>=0?restoreY:scroll.getScrollY();restoreY=-1;render();Ui.restoreScroll(scroll,y);handler.postDelayed(poll,1500);
    }
    @Override public void onPause(){if(scroll!=null)restoreY=scroll.getScrollY();handler.removeCallbacks(poll);super.onPause();}
    @Override protected void onDestroy(){
        handler.removeCallbacksAndMessages(null);if(consentDialog!=null)consentDialog.dismiss();
        if(reports!=null)reports.close();super.onDestroy();
    }
    LinearLayout row(){LinearLayout l=new LinearLayout(activity);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    void text(LinearLayout parent,String s,int size,int color,boolean bold){parent.addView(Ui.text(activity,s,size,color,bold));}
    void gap(LinearLayout l,int n){Ui.gap(l,n);}
    LinearLayout card(String title){return screenCard(body,title);}
    void paragraph(LinearLayout p,String s){text(p,s,14,Ui.MUTED,false);}
    void render(){
        root.removeAllViews();ReportStore.Item item=selected<0?null:reports.item(selected);renderState=item==null?"":item.state();result=null;
        try{facts=item==null?ReportData.snapshot(store,habit,LocalDate.now(),reports):new JSONObject(item.snapshot());if(item!=null&&item.state().equals("complete")){result=new JSONObject(item.result());ReportData.validate(result,item.detail().isEmpty()?ReportDetail.STANDARD:ReportDetail.fromId(item.detail()),1.0,ReportData.english(facts));}}
        catch(JSONException e){facts=new JSONObject();result=null;}
        LinearLayout head=screenHeader(item==null?habit.goal():item.goal());gap(head,5);
        text(head,result==null?S.s(R.string.report_activity_001):S.f(R.string.report_activity_generated_asof,facts.optString("as_of")),12,Ui.MUTED,false);
        if(item!=null&&item.state().equals("complete"))text(head,S.f(R.string.report_activity_generated_on,ReportCatalog.generated(item.completedAt(),ZoneId.systemDefault())),12,Ui.MUTED,false);
        root.addView(head);
        tabs=row();tabs.setPadding(dp(16),0,dp(16),dp(10));
        String[] names={S.s(R.string.report_activity_002),S.s(R.string.report_activity_003),S.s(R.string.report_activity_004),S.s(R.string.report_activity_005)};
        for(int at=0;at<4;at++){final int index=at;TextView b=Ui.button(activity,names[at],at==tab,()->{tab=index;render();});b.setTextSize(14);b.setPadding(dp(5),dp(11),dp(5),dp(11));b.setMinHeight(dp(48));b.setSelected(tab==at);b.setContentDescription(names[at]+(tab==at?S.s(R.string.report_activity_006):S.s(R.string.report_activity_007)));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1);p.setMargins(dp(3),0,dp(3),0);tabs.addView(b,p);}root.addView(tabs);
        scroll=new ScrollView(activity);body=Ui.col(activity);body.setPadding(dp(20),dp(5),dp(20),dp(24));scroll.addView(body);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        if(tab==0)overview(item);else if(tab==1)trends();else if(tab==2)actions();else evidence();
        LinearLayout footer=screenFooter();
        footer.addView(Ui.button(activity,S.s(R.string.report_activity_008),false,this::configure));gap(footer,8);
        addBack(footer);root.addView(footer);
        root.requestApplyInsets();
    }
    LinearLayout aiCard(String title){
        LinearLayout c=card(title);text(c,S.s(R.string.report_activity_009),LABEL_SP,Ui.GREEN,true);gap(c,8);return c;
    }
    void aiEmpty(){
        LinearLayout c=card(S.s(R.string.report_activity_010));
        paragraph(c,S.s(R.string.report_activity_011));
    }
    void overview(ReportStore.Item item){
        if(result!=null){
            LinearLayout lead=aiCard(S.s(R.string.report_activity_012));text(lead,result.optString("headline"),BODY_SP,Ui.INK,false);
            JSONArray items=result.optJSONArray("actions");
            if(items!=null&&items.length()>0){
                JSONObject first=items.optJSONObject(0);gap(lead,14);text(lead,S.s(R.string.report_activity_013),LABEL_SP,Ui.GREEN,true);
                gap(lead,5);text(lead,first.optString("step"),BODY_SP,Ui.INK,false);gap(lead,12);
                lead.addView(Ui.button(activity,S.s(R.string.report_activity_014),false,()->{tab=2;render();}));
                if(!first.has("why")){gap(lead,8);paragraph(lead,S.s(R.string.report_activity_015));}
            }
        }else aiEmpty();
        reviewControl();
        if(result==null&&item!=null){
            LinearLayout c=card(S.s(R.string.report_activity_016));
            paragraph(c,item.state().equals("queued")||item.state().equals("counting")||item.state().equals("sending")?S.s(R.string.report_activity_017):item.state().equals("complete")?S.s(R.string.report_activity_018):item.problem());
            if(item.reserved()>0){gap(c,8);paragraph(c,item.estimated()>0?S.f(R.string.report_activity_cost_estimated,Ui.number(item.estimated())):S.f(R.string.report_activity_cost_reserved,Ui.number(item.reserved())));}
        }
        LinearLayout foot=card(S.s(R.string.report_activity_019));
        if(item!=null&&item.state().equals("complete")){
            paragraph(foot,S.f(R.string.report_activity_cost_guide,Ui.number(item.estimated())));
            gap(foot,6);paragraph(foot,item.model().isEmpty()?S.s(R.string.report_activity_020):S.f(R.string.report_activity_at_generation,ReportBudget.model(item.model()).label(),item.budget()));
            gap(foot,6);paragraph(foot,item.detail().isEmpty()?S.s(R.string.report_activity_021):S.f(R.string.report_activity_depth_line,ReportDetail.fromId(item.detail()).label()));
        }else paragraph(foot,S.s(R.string.report_activity_022));

        List<ReportStore.Item> historyItems=reports.all(habit.id());
        if(historyItems.size()>1){gap(foot,10);foot.addView(Ui.button(activity,S.s(R.string.report_activity_023),false,()->{
            String[] titles=new String[historyItems.size()];for(int i=0;i<titles.length;i++)titles[i]=(historyItems.get(i).state().equals("complete")?ReportCatalog.generated(historyItems.get(i).completedAt(),ZoneId.systemDefault()):S.s(R.string.report_activity_024))+S.f(R.string.report_activity_week_suffix,historyItems.get(i).week());
            new AlertDialog.Builder(activity).setTitle(S.s(R.string.report_activity_023)).setItems(titles,(d,which)->{selected=historyItems.get(which).id();render();}).setNegativeButton(S.s(R.string.report_activity_025),null).show();
        }));}
    }
    void reviewControl(){
        ReportStore.Item current=null;String week=Rules.week(LocalDate.now()).toString();
        for(ReportStore.Item r:reports.all(habit.id()))if(r.week().equals(week)){current=r;break;}
        final ReportStore.Item job=current;
        LinearLayout controls=card(S.s(R.string.report_activity_026));
        ReportBudget.Options options=ReportSettings.options(activity);
        paragraph(controls,S.f(R.string.report_activity_controls_line,ReportBudget.model(options.model()).label(),options.limitYen(),options.detail().label()));
        paragraph(controls,S.f(R.string.report_activity_guide_line,ReportBudget.referenceLabel(options.model(),options.detail())));
        paragraph(controls,ReportConsent.monthly(options,ReportSettings.monthUsed(activity)));
        gap(controls,8);
        if(job!=null&&(job.state().equals("complete")||job.reserved()>0||job.state().equals("queued")||job.state().equals("counting")||job.state().equals("sending"))){
            paragraph(controls,job.state().equals("complete")?S.s(R.string.report_activity_027):job.state().equals("stopped")?S.s(R.string.report_activity_028):S.s(R.string.report_activity_029));
            gap(controls,12);controls.addView(Ui.button(activity,job.state().equals("complete")?S.s(R.string.report_activity_030):S.s(R.string.report_activity_031),true,()->{selected=job.id();render();}));
            if(job.state().equals("stopped")&&job.reserved()>0&&job.result().isEmpty()){
                gap(controls,8);paragraph(controls,S.s(R.string.report_activity_032));
                gap(controls,8);controls.addView(Ui.button(activity,S.s(R.string.report_activity_033),false,()->confirmRelease(job.id())));
            }
        }else{
            if(!ReportSettings.featureEnabled(activity)){
                paragraph(controls,S.s(R.string.report_activity_034));gap(controls,12);
                controls.addView(Ui.button(activity,S.s(R.string.report_activity_035),false,()->startActivity(MainActivity.settingsIntent(activity))));return;
            }
            String reason=!ReportSettings.configured(activity)?(ReportSettings.habitEnabled(activity,habit.id())?S.s(R.string.report_activity_036):S.s(R.string.report_activity_037)):!ReportSettings.habitEnabled(activity,habit.id())?S.s(R.string.report_activity_038):S.s(R.string.report_activity_039);
            paragraph(controls,reason);gap(controls,12);
            controls.addView(Ui.button(activity,S.s(R.string.report_activity_040),true,()->{
                if(!ReportSettings.active(activity,habit.id())){if(!ReportSettings.featureEnabled(activity))startActivity(MainActivity.settingsIntent(activity));else configure();return;}
                generate();
            }));
        }

    }
    void tile(LinearLayout row,String title,String value){
        LinearLayout c=Ui.col(activity);text(c,title,12,Ui.MUTED,false);gap(c,5);TextView t=Ui.text(activity,value,22,Ui.GREEN,true);t.setSingleLine(true);t.setAutoSizeTextTypeUniformWithConfiguration(12,22,1,android.util.TypedValue.COMPLEX_UNIT_SP);c.addView(t);row.addView(c,new LinearLayout.LayoutParams(0,-2,1));
    }
    void trends(){
        if(result==null)aiEmpty();
        else{
            JSONArray a=result.optJSONArray("insights");if(a!=null)for(int i=0;i<a.length();i++){
                JSONObject x=a.optJSONObject(i);LinearLayout insight=aiCard(x.optString("title"));
                text(insight,S.s(R.string.report_activity_041),11,Ui.MUTED,false);gap(insight,5);text(insight,x.optString("detail"),BODY_SP,Ui.INK,false);
            }
        }
        LinearLayout stats=card(S.s(R.string.report_activity_042));LinearLayout tiles=row();
        tile(tiles,S.s(R.string.report_activity_043),S.p(R.plurals.main_days,facts.optInt("streak"),facts.optInt("streak")));tile(tiles,S.s(R.string.report_activity_044),S.p(R.plurals.main_days,facts.optInt("total"),facts.optInt("total")));tile(tiles,S.s(R.string.report_activity_045),S.p(R.plurals.main_days,facts.optInt("best"),facts.optInt("best")));stats.addView(tiles);
        gap(stats,8);paragraph(stats,S.f(R.string.report_activity_covers,facts.optString("as_of"))+(selected<0?S.s(R.string.report_activity_046):S.s(R.string.report_activity_047)));
        LinearLayout c=card(S.s(R.string.report_activity_048));paragraph(c,S.s(R.string.report_activity_049));gap(c,8);
        c.addView(new ReportVisuals(activity,facts,ReportVisuals.WEEKDAY),new LinearLayout.LayoutParams(-1,dp(210)));
        paragraph(c,S.s(R.string.report_activity_050));
        ReportChartData data=ReportVisuals.chartData(facts);
        if(data!=null){
            LinearLayout history=card(data.numeric?S.s(R.string.report_activity_051):S.s(R.string.report_activity_052));
            paragraph(history,S.f(R.string.report_activity_last28,shortDate(data.start.toString()),shortDate(data.end.toString())));
            if(data.numeric){
                gap(history,8);text(history,S.p(R.plurals.report_activity_amount_total,data.measured,Ui.number(data.amountTotal)+Ui.unit(data.unit),data.measured),BODY_SP,Ui.INK,true);
            }
            boolean drawable=data.numeric?data.measured>0:facts.optInt("total")>0;
            if(drawable){gap(history,8);history.addView(new ReportVisuals(activity,facts,ReportVisuals.SERIES),new LinearLayout.LayoutParams(-1,dp(160)));}
            gap(history,8);
            paragraph(history,data.numeric?data.measured>0?S.s(R.string.report_activity_053):S.s(R.string.report_activity_054):drawable?S.s(R.string.report_activity_055):S.s(R.string.report_activity_056));
        }
        JSONArray runs=facts.optJSONArray("runs");if(runs!=null&&runs.length()>0){
            LinearLayout periods=card(S.s(R.string.report_activity_057));for(int i=Math.max(0,runs.length()-3);i<runs.length();i++){
                JSONObject run=runs.optJSONObject(i);if(run==null)continue;
                text(periods,shortDate(run.optString("first"))+" → "+shortDate(run.optString("last")),14,Ui.INK,true);
                paragraph(periods,S.p(R.plurals.report_activity_run,run.optInt("achieved"),run.optInt("achieved"),run.optBoolean("ended")?S.s(R.string.report_activity_058):S.s(R.string.report_activity_059)));gap(periods,10);
            }paragraph(periods,S.s(R.string.report_activity_060));
        }
    }
    void actions(){
        if(result==null){aiEmpty();return;}
        JSONArray items=result.optJSONArray("actions");if(items==null)return;
        for(int i=0;i<items.length();i++){
            JSONObject x=items.optJSONObject(i);LinearLayout c=aiCard((i+1)+". "+x.optString("title"));
            if(x.has("why")){text(c,S.s(R.string.report_activity_061),LABEL_SP,Ui.GREEN,true);gap(c,4);text(c,x.optString("why"),BODY_SP,Ui.INK,false);gap(c,14);}
            String context=x.optString("cue");
            if(!context.isEmpty()){
                flowBox(c,S.s(R.string.report_activity_062),context,Ui.PALE);
                c.addView(new ReportVisuals(activity,facts,ReportVisuals.ARROW),new LinearLayout.LayoutParams(-1,dp(24)));
            }
            flowBox(c,S.s(R.string.report_activity_063),x.optString("step"),Ui.BG);
            c.addView(new ReportVisuals(activity,facts,ReportVisuals.ARROW),new LinearLayout.LayoutParams(-1,dp(24)));
            flowBox(c,S.s(R.string.report_activity_064),x.optString("effect"),Ui.PALE);
        }
    }
    void flowBox(LinearLayout c,String label,String value,int color){
        LinearLayout box=Ui.col(activity);box.setPadding(dp(12),dp(10),dp(12),dp(10));box.setBackground(Ui.bg(activity,color,12));
        text(box,label,LABEL_SP,Ui.GREEN,true);gap(box,4);text(box,value,BODY_SP,Ui.INK,false);c.addView(box,new LinearLayout.LayoutParams(-1,-2));
    }
    void evidence(){
        if(result==null){aiEmpty();return;}
        if(result!=null){
            JSONArray lenses=result.optJSONArray("lenses");if(lenses!=null)for(int i=0;i<lenses.length();i++){
                JSONObject x=lenses.optJSONObject(i);LinearLayout c=aiCard(x.optString("name"));text(c,x.optString("detail"),BODY_SP,Ui.INK,false);gap(c,8);
                String source=x.optString("source_id");boolean known=false;
                for(String[] s:ReportData.sources())if(s[0].equals(source)){known=true;text(c,S.s(R.string.report_activity_065),11,Ui.GREEN,true);gap(c,8);c.addView(Ui.button(activity,s[2]+" ↗",false,()->openSource(s[3])));break;}
                if(!known)text(c,S.s(R.string.report_activity_066),11,Ui.MUTED,false);
            }
        }
        LinearLayout limits=card(S.s(R.string.report_activity_067));
        JSONArray uncertainty=result==null?facts.optJSONArray("limitations"):result.optJSONArray("limits");
        if(uncertainty!=null)for(int i=0;i<Math.min(3,uncertainty.length());i++){paragraph(limits,S.s(R.string.report_activity_bullet)+uncertainty.optString(i));gap(limits,8);}
        LinearLayout basis=card(S.s(R.string.report_activity_068));paragraph(basis,S.s(R.string.report_activity_069));
        gap(basis,10);paragraph(basis,S.s(R.string.report_activity_070));
    }
    String shortDate(String day){try{LocalDate d=LocalDate.parse(day);return d.getMonthValue()+"/"+d.getDayOfMonth();}catch(Exception e){return day;}}
    void openSource(String url){try{activity.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}catch(ActivityNotFoundException e){Toast.makeText(activity,S.s(R.string.report_activity_071),Toast.LENGTH_LONG).show();}}
    void generate(){
        if(consentDialog!=null&&consentDialog.isShowing())return;
        if(!ReportSettings.active(activity,habit.id())){if(!ReportSettings.featureEnabled(activity))startActivity(MainActivity.settingsIntent(activity));else configure();return;}
        ReportBudget.Options approved=ReportSettings.options(activity);
        consentDialog=ReportConsent.manual(activity,habit.goal(),approved,()->{
            try{
                selected=ReportRunner.enqueue(activity,habit,approved);ReportRunner.work(activity,null);render();
            }catch(JSONException|IllegalArgumentException e){
                Toast.makeText(activity,e instanceof IllegalArgumentException&&e.getMessage()!=null?e.getMessage():S.s(R.string.report_activity_072),Toast.LENGTH_LONG).show();render();
            }
        });
        consentDialog.setOnDismissListener(d->consentDialog=null);
    }
    /** A person-attested release of an unconfirmed paid request; it never resends anything by itself. */
    void confirmRelease(long id){
        Ui.show(Ui.sheet(activity,"",S.s(R.string.report_activity_073),
            S.s(R.string.report_activity_074),
            S.s(R.string.report_activity_075),()->{
                boolean released=reports.releaseUnconfirmed(id);
                Toast.makeText(activity,released?S.s(R.string.report_activity_076):S.s(R.string.report_activity_077),Toast.LENGTH_LONG).show();
                render();
            }),activity);
    }
    void configure(){startActivity(ReportSettingsActivity.intent(this));}
}

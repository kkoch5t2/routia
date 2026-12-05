package app.routia;

import android.app.*;
import android.content.*;
import android.graphics.Color;
import android.os.*;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.time.*;
import java.util.*;

/** One shared form for credentials and spending; target switches are independent. */
public final class ReportSettingsActivity extends ReportScreenActivity {
    private LinearLayout body;
    private ScrollView scroll;
    AlertDialog consentDialog;
    private RadioGroup models,details;
    private SeekBar budget,monthly;
    private EditText keyInput;
    private TextView amount,preview,monthlyAmount,monthlyStatus,monthlyWarning,error,weeklyAmount,weeklyFormula,weeklyFooter,noticeStatus,featureStatus;
    private final Map<Long,Switch> targets=new LinkedHashMap<>();
    /** This month's committed amount, read on open/resume instead of on every slider step. */
    private java.math.BigDecimal monthUsed;
    static Intent intent(Context c){return new Intent(c,ReportSettingsActivity.class);}
    @Override public void onCreate(Bundle state){
        super.onCreate(state);getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);SensitiveActions.protectWindow(getWindow());build();
        if(state!=null){
            String draftModel=state.getString("model",ReportSettings.options(this).model());
            for(int at=0;at<models.getChildCount();at++){RadioButton radio=(RadioButton)models.getChildAt(at);if(draftModel.equals(radio.getTag()))models.check(radio.getId());}
            String draftDetail=state.getString("detail",ReportSettings.options(this).detail().id);
            for(int at=0;at<details.getChildCount();at++){RadioButton radio=(RadioButton)details.getChildAt(at);if(draftDetail.equals(radio.getTag()))details.check(radio.getId());}
            budget.setProgress(state.getInt("budget",budget.getProgress()));
            monthly.setProgress(state.getInt("monthly",monthly.getProgress()));
            for(Map.Entry<Long,Switch> target:targets.entrySet())target.getValue().setChecked(state.getBoolean("target_"+target.getKey(),target.getValue().isChecked()));
            refresh();Ui.restoreScroll(scroll,state.getInt("scroll"));
        }
    }
    @Override public void onSaveInstanceState(Bundle state){
        super.onSaveInstanceState(state);state.putString("model",selected().model());state.putString("detail",selected().detail().id);state.putInt("budget",budget.getProgress());state.putInt("monthly",monthly.getProgress());state.putInt("scroll",scroll.getScrollY());
        for(Map.Entry<Long,Switch> target:targets.entrySet())state.putBoolean("target_"+target.getKey(),target.getValue().isChecked());
        // Unsaved credentials deliberately never enter saved instance state.
    }
    private void build(){
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        LinearLayout root=screenRoot();root.addView(screenHeader(S.s(R.string.report_settings_activity_001)));
        scroll=new ScrollView(activity);body=Ui.col(activity);body.setPadding(dp(20),dp(5),dp(20),dp(24));scroll.addView(body);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout purpose=card(S.s(R.string.report_settings_activity_002));
        String priceNotice=ReportBudget.priceNotice(java.time.LocalDate.now());if(priceNotice!=null){text(purpose,priceNotice,14,Ui.RED,true);gap(purpose,8);}
        text(purpose,S.s(R.string.report_settings_activity_003),16,Ui.GREEN,true);gap(purpose,8);
        note(purpose,S.s(R.string.report_settings_activity_004));

        gap(purpose,10);featureStatus=text(purpose,"",14,Ui.GREEN,true);featureStatus.setTag("review_feature_status");
        note(purpose,S.s(R.string.report_settings_activity_005));

        LinearLayout week=card(S.s(R.string.report_settings_activity_006));
        weeklyAmount=text(week,"",28,Ui.GREEN,true);gap(week,8);
        weeklyFormula=text(week,"",15,Ui.INK,true);gap(week,10);
        note(week,S.s(R.string.report_settings_activity_007));

        ReportBudget.Options current=ReportSettings.options(activity);
        LinearLayout modelBox=card(S.s(R.string.report_settings_activity_008));models=new RadioGroup(activity);models.setContentDescription(S.s(R.string.report_settings_activity_009));
        for(ReportBudget.Model m:ReportBudget.MODELS){
            RadioButton r=Ui.choice(activity,m.label(),m.detail());r.setTag(m.id());models.addView(r);
            if(m.id().equals(current.model()))models.check(r.getId());
        }modelBox.addView(models);gap(modelBox,8);
        note(modelBox,S.s(R.string.report_settings_activity_010));

        LinearLayout limit=card(S.s(R.string.report_settings_activity_011));
        amount=text(limit,"",30,Ui.GREEN,true);
        budget=new SeekBar(activity);budget.setContentDescription(S.s(R.string.report_settings_activity_012));budget.setMax((ReportBudget.MAX_YEN-ReportBudget.MIN_YEN)/ReportBudget.STEP_YEN);budget.setProgress((current.limitYen()-ReportBudget.MIN_YEN)/ReportBudget.STEP_YEN);limit.addView(budget,new LinearLayout.LayoutParams(-1,dp(52)));
        note(limit,S.s(R.string.report_settings_activity_013));gap(limit,10);
        preview=text(limit,"",14,Ui.INK,true);gap(limit,10);
        note(limit,S.s(R.string.report_settings_activity_014));gap(limit,8);
        note(limit,S.s(R.string.report_settings_activity_015));

        LinearLayout month=card(S.s(R.string.report_settings_activity_016));
        monthlyAmount=text(month,"",30,Ui.GREEN,true);
        monthly=new SeekBar(activity);monthly.setContentDescription(S.s(R.string.report_settings_activity_017));monthly.setMax((ReportBudget.MONTHLY_MAX_YEN-ReportBudget.MONTHLY_MIN_YEN)/ReportBudget.MONTHLY_STEP_YEN);monthly.setProgress((current.monthlyYen()-ReportBudget.MONTHLY_MIN_YEN)/ReportBudget.MONTHLY_STEP_YEN);month.addView(monthly,new LinearLayout.LayoutParams(-1,dp(52)));
        note(month,S.s(R.string.report_settings_activity_018));gap(month,10);
        monthlyStatus=text(month,"",14,Ui.INK,true);
        monthlyWarning=text(month,"",14,Ui.RED,true);monthlyWarning.setVisibility(View.GONE);gap(month,10);
        note(month,S.s(R.string.report_settings_activity_019));gap(month,8);
        note(month,S.s(R.string.report_settings_activity_020));

        LinearLayout detailBox=card(S.s(R.string.report_settings_activity_021));
        note(detailBox,S.s(R.string.report_settings_activity_022));gap(detailBox,8);
        details=new RadioGroup(activity);details.setContentDescription(S.s(R.string.report_settings_activity_023));
        for(ReportDetail d:ReportDetail.values()){
            RadioButton r=Ui.choice(activity,d.label(),S.f(R.string.report_settings_activity_choice_range,d.description(),d.range()));r.setTag(d.id);details.addView(r);
            if(d==current.detail())details.check(r.getId());
        }detailBox.addView(details);gap(detailBox,8);
        note(detailBox,S.s(R.string.report_settings_activity_024));

        LinearLayout habits=card(S.s(R.string.report_settings_activity_025));
        note(habits,S.s(R.string.report_settings_activity_026));gap(habits,8);
        for(Store.Habit h:Store.get(activity).habits()){
            Switch s=new Switch(activity);s.setText(h.goal());s.setTextColor(Ui.ink(activity,Ui.INK));s.setTextSize(16);s.setMinHeight(dp(56));s.setChecked(ReportSettings.habitEnabled(activity,h.id()));targets.put(h.id(),s);habits.addView(s);
            habits.addView(Ui.button(activity,S.s(R.string.report_settings_activity_027),false,()->requestSave(()->{startActivity(ReportActivity.intent(this,h.id()).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP));finish();})));gap(habits,12);
        }
        if(targets.isEmpty())note(habits,S.s(R.string.report_settings_activity_028));
        gap(habits,8);note(habits,S.s(R.string.report_settings_activity_029));

        LinearLayout notices=card(S.s(R.string.report_settings_activity_030));
        note(notices,S.s(R.string.report_settings_activity_031));
        gap(notices,8);noticeStatus=text(notices,"",14,Ui.GREEN,true);
        notices.addView(Ui.button(activity,S.s(R.string.report_settings_activity_032),false,()->ReportNotices.permission(this)));
        LinearLayout connection=card(S.s(R.string.report_settings_activity_033));
        text(connection,ReportSettings.configured(activity)?S.s(R.string.report_settings_activity_034):S.s(R.string.report_settings_activity_035),14,Ui.GREEN,true);gap(connection,8);
        keyInput=new EditText(activity);keyInput.setSingleLine(true);keyInput.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);keyInput.setHint(ReportSettings.configured(activity)?S.s(R.string.report_settings_activity_036):S.s(R.string.report_settings_activity_037));keyInput.setTextColor(Ui.ink(activity,Ui.INK));keyInput.setSaveEnabled(false);SensitiveActions.protect(keyInput);connection.addView(keyInput,new LinearLayout.LayoutParams(-1,dp(56)));gap(connection,8);
        note(connection,S.s(R.string.report_settings_activity_038));
        if(ReportSettings.configured(activity)){gap(connection,12);connection.addView(Ui.button(activity,S.s(R.string.report_settings_activity_039),false,()->SensitiveActions.protect(new AlertDialog.Builder(activity).setTitle(S.s(R.string.report_settings_activity_040)).setMessage(S.s(R.string.report_settings_activity_041)).setPositiveButton(S.s(R.string.report_settings_activity_042),(d,w)->{
            try{ReportSettings.deleteKey(activity);finish();}
            catch(RuntimeException failure){Toast.makeText(activity,S.s(R.string.report_settings_activity_043),Toast.LENGTH_LONG).show();}
        }).setNegativeButton(S.s(R.string.report_settings_activity_044),null).show())));}

        LinearLayout info=card(S.s(R.string.report_settings_activity_045));
        note(info,S.s(R.string.report_settings_activity_046));gap(info,8);
        note(info,S.s(R.string.report_settings_activity_fx_note));gap(info,8);
        note(info,S.s(R.string.report_settings_activity_047));gap(info,8);
        note(info,S.s(R.string.report_settings_activity_048));
        error=Ui.text(activity,"",13,Ui.RED,false);
        LinearLayout foot=screenFooter();weeklyFooter=Ui.text(activity,"",16,Ui.GREEN,true);foot.addView(weeklyFooter);gap(foot,6);foot.addView(error);foot.addView(Ui.button(activity,S.s(R.string.report_settings_activity_049),true,this::save));gap(foot,12);addBack(foot);root.addView(foot);
        models.setOnCheckedChangeListener((g,id)->refresh());details.setOnCheckedChangeListener((g,id)->refresh());SeekBar.OnSeekBarChangeListener sliders=new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar s,int p,boolean u){refresh();}public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}};
        budget.setOnSeekBarChangeListener(sliders);monthly.setOnSeekBarChangeListener(sliders);
        for(Switch s:targets.values())s.setOnCheckedChangeListener((v,on)->refresh());
        error.setVisibility(View.GONE);error.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        loadMonthUsed();refresh();root.requestApplyInsets();
    }
    private ReportBudget.Options selected(){
        RadioButton r=models.findViewById(models.getCheckedRadioButtonId());
        RadioButton d=details.findViewById(details.getCheckedRadioButtonId());
        return new ReportBudget.Options(r.getTag().toString(),ReportBudget.MIN_YEN+budget.getProgress()*ReportBudget.STEP_YEN,ReportDetail.fromId(d.getTag().toString()),
            ReportBudget.MONTHLY_MIN_YEN+monthly.getProgress()*ReportBudget.MONTHLY_STEP_YEN);
    }
    private void loadMonthUsed(){
        try{monthUsed=ReportSettings.monthUsed(activity);}
        catch(RuntimeException e){monthUsed=null;}
    }
    private void refresh(){
        featureStatus.setText(ReportSettings.featureEnabled(this)?S.s(R.string.report_settings_activity_050):S.s(R.string.report_settings_activity_051));
        ReportBudget.Options o=selected();amount.setText(S.f(R.string.report_settings_activity_cap_label,o.limitYen()));
        for(int at=0;at<models.getChildCount();at++){
            RadioButton radio=(RadioButton)models.getChildAt(at);ReportBudget.Model m=ReportBudget.model(radio.getTag().toString());
            radio.setText(S.f(R.string.report_settings_activity_model_choice,m.detail(),ReportBudget.allDepthLabel(m.id())));
        }
        for(int at=0;at<details.getChildCount();at++){
            RadioButton radio=(RadioButton)details.getChildAt(at);ReportDetail d=ReportDetail.fromId(radio.getTag().toString());
            radio.setText(S.f(R.string.report_settings_activity_depth_choice,d.description(),d.range(),ReportBudget.referenceLabel(o.model(),d)));
        }
        long count=targets.values().stream().filter(Switch::isChecked).count();
        String total=String.format(java.util.Locale.JAPAN,"%,d",count*o.limitYen());
        weeklyAmount.setText(S.f(R.string.report_settings_activity_weekly_amount,total));
        weeklyFormula.setText(S.f(R.string.report_settings_activity_weekly_formula,o.limitYen(),count));
        weeklyFooter.setText(S.f(R.string.report_settings_activity_weekly_footer,total,count));
        try{
            ReportBudget.Reservation r=ReportBudget.reserve(o,ReportBudget.INPUT_LIMIT,LocalDate.now());
            preview.setText(S.f(R.string.report_settings_activity_preview,ReportBudget.referenceLabel(o.model(),o.detail()),r.reservedYen().setScale(0,java.math.RoundingMode.CEILING).toPlainString()));
        }catch(IllegalArgumentException e){preview.setText(e.getMessage());}
        monthlyAmount.setText(S.f(R.string.report_settings_activity_monthly_cap_label,o.monthlyYen()));
        monthlyStatus.setText(monthUsed==null?S.s(R.string.report_settings_activity_052):ReportConsent.monthly(o,monthUsed)+"\n"+S.f(R.string.report_settings_activity_switches,YearMonth.now().plusMonths(1).getMonthValue()));
        boolean inconsistent=o.monthlyYen()<o.limitYen();
        monthlyWarning.setText(inconsistent?S.s(R.string.report_settings_activity_053):"");
        monthlyWarning.setVisibility(inconsistent?View.VISIBLE:View.GONE);
        if(Build.VERSION.SDK_INT>=30){budget.setStateDescription(S.f(R.string.report_settings_activity_yen,o.limitYen()));monthly.setStateDescription(S.f(R.string.report_settings_activity_yen,o.monthlyYen()));}
    }
    private void save(){requestSave(this::finish);}
    private void requestSave(Runnable after){
        if(consentDialog!=null&&consentDialog.isShowing())return;
        ReportBudget.Options options=selected();
        try{options.requireConsistent();}
        catch(IllegalArgumentException e){error.setText(e.getMessage());error.setVisibility(View.VISIBLE);return;}
        Map<Long,Boolean> enabled=new LinkedHashMap<>();List<String> goals=new ArrayList<>();
        for(Map.Entry<Long,Switch> e:targets.entrySet()){
            enabled.put(e.getKey(),e.getValue().isChecked());
            if(e.getValue().isChecked())goals.add(e.getValue().getText().toString());
        }
        if(!ReportSettings.featureEnabled(this)||goals.isEmpty()){persist(options,enabled,after,false);return;}
        consentDialog=ReportConsent.settings(activity,options,goals,()->persist(options,enabled,after,true));
        consentDialog.setOnDismissListener(d->consentDialog=null);
    }
    private void persist(ReportBudget.Options options,Map<Long,Boolean> enabled,Runnable after,boolean feesConfirmed){
        try{
            synchronized(ReportSettings.class){
                if(ReportSettings.featureEnabled(this)&&enabled.containsValue(true)&&!feesConfirmed)
                    throw new IllegalArgumentException(S.s(R.string.report_settings_activity_054));
                String value=keyInput.getText().toString().trim();
                if(!value.isEmpty())ReportSettings.saveKey(activity,value);
                ReportSettings.saveOptions(activity,options,enabled);
            }
            keyInput.setText("");Toast.makeText(activity,S.s(R.string.report_settings_activity_055),Toast.LENGTH_SHORT).show();after.run();
        }catch(Exception e){
            android.util.Log.e("RoutiaReports","Settings save failed: "+e.getClass().getSimpleName());
            error.setText(e instanceof IllegalArgumentException?e.getMessage():S.s(R.string.report_settings_activity_056));error.setVisibility(View.VISIBLE);
        }
    }
    @Override protected void onResume(){
        super.onResume();if(featureStatus!=null){loadMonthUsed();refresh();}if(noticeStatus!=null)noticeStatus.setText(ReportNotices.allowed(this)?S.s(R.string.report_settings_activity_057):S.s(R.string.report_settings_activity_058));
        ReportNotices.deliverPending(this);
    }
    @Override protected void onStop(){
        if(consentDialog!=null)consentDialog.dismiss();
        keyInput.setText("");super.onStop();
    }
    private LinearLayout card(String title){return screenCard(body,title);}
    private TextView text(LinearLayout p,String s,int n,int color,boolean bold){TextView t=Ui.text(activity,s,n,color,bold);p.addView(t);return t;}
    private void note(LinearLayout p,String s){text(p,s,14,Ui.MUTED,false);}
    private void gap(LinearLayout p,int n){Ui.gap(p,n);}
}

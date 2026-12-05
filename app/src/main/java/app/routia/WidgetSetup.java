package app.routia;
import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.graphics.*;
import android.widget.*;
/** Always opens a useful screen, including after a launcher rejects a request. */
final class WidgetSetup {
    static void show(Activity a){show(a,false);}
    static void showProgress(Activity a){show(a,true);}
    private static void show(Activity a,boolean progress){
        ComponentName provider=new ComponentName(a,progress?ProgressWidget.class:HabitWidget.class);
        AppWidgetManager manager=a.getSystemService(AppWidgetManager.class);
        TextView[] statusRef={null};Dialog dialog=new Dialog(a){@Override public void onWindowFocusChanged(boolean focused){super.onWindowFocusChanged(focused);if(focused&&statusRef[0]!=null){int count=manager.getAppWidgetIds(provider).length;if(count>0)statusRef[0].setText(S.s(R.string.widget_setup_001));}}};LinearLayout box=Ui.col(a);box.setPadding(Ui.dp(a,24),Ui.dp(a,24),Ui.dp(a,24),Ui.dp(a,24));box.setBackground(Ui.bg(a,Color.WHITE,24));
        box.addView(Ui.text(a,progress?S.s(R.string.widget_setup_002):S.s(R.string.widget_setup_003),24,Ui.INK,true));Ui.gap(box,12);
        TextView status=Ui.text(a,"",14,Ui.GREEN,true);box.addView(status);statusRef[0]=status;Ui.gap(box,16);
        box.addView(progress?ProgressWidget.preview(a):WidgetCollections.preview(a,WidgetCollections.RECORD));Ui.gap(box,18);
        Runnable refresh=()->{int count=manager.getAppWidgetIds(provider).length;status.setText(count>0?S.p(R.plurals.widget_setup_placed,count,count):S.s(R.string.widget_setup_004));};refresh.run();
        box.addView(Ui.button(a,S.s(R.string.widget_setup_005),true,()->{
            if(!manager.isRequestPinAppWidgetSupported()){status.setText(S.s(R.string.widget_setup_006));return;}
            try{boolean sent=manager.requestPinAppWidget(provider,null,PendingIntent.getBroadcast(a,progress?92:91,new Intent().setComponent(provider).setAction(progress?ProgressWidget.PINNED:"app.routia.WIDGET_PINNED"),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE));
                status.setText(sent?S.s(R.string.widget_setup_007):S.s(R.string.widget_setup_008));
            }catch(IllegalStateException|SecurityException e){status.setText(S.s(R.string.widget_setup_008));}
        }));Ui.gap(box,20);
        box.addView(Ui.text(a,S.s(R.string.widget_setup_009),16,Ui.INK,true));Ui.gap(box,8);box.addView(Ui.text(a,S.f(R.string.widget_setup_steps,progress?S.s(R.string.widget_setup_010):S.s(R.string.widget_setup_011)),14,Ui.MUTED,false));Ui.gap(box,10);box.addView(Ui.text(a,S.s(R.string.widget_setup_012),13,Ui.MUTED,false));Ui.gap(box,20);box.addView(Ui.outline(a,S.s(R.string.widget_setup_013),dialog::dismiss));
        ScrollView scroll=new ScrollView(a);scroll.addView(box);dialog.setContentView(scroll);dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);Ui.show(dialog,a);
    }
    private WidgetSetup(){}
}

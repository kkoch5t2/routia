package app.routia;
import android.app.*;
import android.content.*;
public class FocusReceiver extends BroadcastReceiver {
    static void channel(Context c){c.getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel("focus_end",S.s(R.string.focus_receiver_001),NotificationManager.IMPORTANCE_DEFAULT));}
    @Override public void onReceive(Context c,Intent i){
        if(!Focus.complete(c))return;
        channel(c);NotificationManager nm=c.getSystemService(NotificationManager.class);
        if(!Reminders.allowed(c))return;
        PendingIntent open=PendingIntent.getActivity(c,90,new Intent(c,FocusActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        try{nm.notify("focus",2,new Notification.Builder(c,"focus_end").setSmallIcon(R.drawable.ic_notification).setContentTitle(S.s(R.string.focus_receiver_002)).setContentText(S.s(R.string.focus_receiver_003)).setContentIntent(open).setAutoCancel(true).setVisibility(Notification.VISIBILITY_PRIVATE).build());}catch(SecurityException ignored){}
    }
}

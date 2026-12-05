package app.routia;
import android.app.*;
import android.content.*;
import android.net.Uri;
import android.widget.*;
public final class Learn {
    static String[][] tips(){return new String[][]{
        {S.s(R.string.learn_001),S.s(R.string.learn_002),S.s(R.string.learn_003),S.s(R.string.learn_004),"https://doi.org/10.1002/ejsp.674"},
        {S.s(R.string.learn_005),S.s(R.string.learn_006),S.s(R.string.learn_007),"Gollwitzer & Sheeran, 2006","https://doi.org/10.1016/S0065-2601(06)38002-1"},
        {S.s(R.string.learn_008),S.s(R.string.learn_009),S.s(R.string.learn_010),S.s(R.string.learn_004),"https://doi.org/10.1002/ejsp.674"},
        {S.s(R.string.learn_011),S.s(R.string.learn_012),S.s(R.string.learn_013),S.s(R.string.learn_014),"https://doi.org/10.1037/bul0000025"}
    };}
    static void show(Activity a,int index){String[][] tips=tips();String[] t=tips[Math.floorMod(index,tips.length)];Dialog d=Ui.sheet(a,"ROUTIA LAB  /  "+t[3],t[1],t[0]+"\n\n"+t[2],S.s(R.string.learn_015),null);
        Ui.show(d,a);
    }
    private Learn(){}
}

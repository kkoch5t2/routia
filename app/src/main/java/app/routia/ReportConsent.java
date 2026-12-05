package app.routia;

import android.app.*;
import java.util.*;

final class ReportConsent {
    static String price(ReportBudget.Options o){
        return S.f(R.string.report_consent_summary,ReportBudget.model(o.model()).label(),o.detail().label(),o.limitYen(),o.monthlyYen(),ReportBudget.referenceLabel(o.model(),o.detail()));
    }
    /** This month's committed amount against the monthly cap; the month is the device's local calendar month. */
    static String monthly(ReportBudget.Options o,java.math.BigDecimal used){
        return S.f(R.string.report_consent_monthly,
            used.setScale(0,java.math.RoundingMode.CEILING).intValue(),o.monthlyYen(),ReportBudget.monthlyRemaining(o.monthlyYen(),used).setScale(0,java.math.RoundingMode.FLOOR).intValue());
    }
    static AlertDialog manual(Activity a,String goal,ReportBudget.Options o,Runnable accept){
        return SensitiveActions.protect(new AlertDialog.Builder(a).setTitle(S.s(R.string.report_consent_001))
            .setMessage(S.f(R.string.report_consent_manual_msg,goal,price(o),monthly(o,ReportSettings.monthUsed(a))))
            .setNegativeButton(S.s(R.string.report_consent_002),null).setPositiveButton(S.s(R.string.report_consent_003),(d,w)->accept.run()).show());
    }
    static AlertDialog enable(Activity a,ReportBudget.Options o,List<String> goals,Runnable accept){
        String total=String.format(java.util.Locale.ROOT,"%,d",goals.size()*o.limitYen());
        String targets=goals.isEmpty()?S.s(R.string.report_consent_004):String.join(S.s(R.string.report_consent_005),goals);
        return SensitiveActions.protect(new AlertDialog.Builder(a).setTitle(S.s(R.string.report_consent_006))
            .setMessage(S.f(R.string.report_consent_enable_msg,targets,price(o),total,o.limitYen(),goals.size()))
            .setNegativeButton(S.s(R.string.report_consent_007),null).setPositiveButton(S.s(R.string.report_consent_008),(d,w)->accept.run()).show());
    }
    static AlertDialog settings(Activity a,ReportBudget.Options o,List<String> goals,Runnable accept){
        String total=String.format(java.util.Locale.ROOT,"%,d",goals.size()*o.limitYen());
        return SensitiveActions.protect(new AlertDialog.Builder(a).setTitle(S.s(R.string.report_consent_009))
            .setMessage(S.f(R.string.report_consent_settings_msg,String.join(S.s(R.string.report_consent_010),goals),price(o),total,o.limitYen(),goals.size()))
            .setNegativeButton(S.s(R.string.report_consent_011),null).setPositiveButton(S.s(R.string.report_consent_012),(d,w)->accept.run()).show());
    }
    private ReportConsent(){}
}

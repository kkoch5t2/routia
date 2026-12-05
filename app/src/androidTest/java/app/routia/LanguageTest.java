package app.routia;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import org.json.JSONObject;
import java.time.LocalDate;

/** Language selection: strings, outside text (notification channel), stored data and the English paid-report path. Runs only in the disposable QA app. */
final class LanguageTest {
    private int checks;
    private void check(boolean ok, String message) { checks++; if (!ok) throw new AssertionError(message); }
    private static boolean hasJapanese(String text) {
        for (int i = 0; i < text.length(); i++) {
            Character.UnicodeScript script = Character.UnicodeScript.of(text.charAt(i));
            if (script == Character.UnicodeScript.HIRAGANA || script == Character.UnicodeScript.KATAKANA || script == Character.UnicodeScript.HAN) return true;
        }
        return false;
    }

    int run(Context context) throws Exception {
        try {
            AppLanguage.pinForTests("ja");
            check("ja".equals(S.locale().getLanguage()) && S.japanese(), "Japanese pin selects Japanese resources");
            String channelJa = S.s(R.string.reminders_003), unitJa = Ui.unit("分"), timesJa = Ui.unit("回");
            check(hasJapanese(channelJa) && "分".equals(unitJa) && "回".equals(timesJa), "Japanese strings and units");
            check(Ui.dangerous("記録を削除"), "Japanese danger words");

            AppLanguage.pinForTests("en");
            check("en".equals(S.locale().getLanguage()) && !S.japanese(), "English pin selects English resources");
            String channelEn = S.s(R.string.reminders_003);
            check(!hasJapanese(channelEn) && !channelEn.equals(channelJa), "English channel name differs and has no Japanese");
            check(" min".equals(Ui.unit("分")) && " times".equals(Ui.unit("回")) && "pages".equals(Ui.unit("pages")), "English unit display keeps stored units canonical");
            check(Ui.dangerous("Delete record") && !Ui.dangerous("Save record"), "English danger words");
            check(!hasJapanese(AppLanguage.label(AppLanguage.SYSTEM)), "Follow-device label is English");
            check("日本語".equals(AppLanguage.label(AppLanguage.JAPANESE)) && "English".equals(AppLanguage.label(AppLanguage.ENGLISH)), "Language names stay in their own language");

            // Outside-the-screen text follows the change: the notification channel is re-created with the new name.
            NotificationManager manager = context.getSystemService(NotificationManager.class);
            AppLanguage.pinForTests("ja");
            AppLanguage.onLanguageChanged(context);
            NotificationChannel ja = manager.getNotificationChannel("daily_steps_v2");
            check(ja != null && channelJa.contentEquals(ja.getName()), "Reminder channel renamed in Japanese");
            AppLanguage.pinForTests("en");
            AppLanguage.onLanguageChanged(context);
            NotificationChannel en = manager.getNotificationChannel("daily_steps_v2");
            check(en != null && channelEn.contentEquals(en.getName()), "Reminder channel renamed in English");

            // Stored data is language independent: the same rows read back after a switch.
            try (Store store = new Store(context, "language-qa.db"); ReportStore reports = new ReportStore(context, "language-reports-qa.db")) {
                LocalDate today = LocalDate.now();
                AppLanguage.pinForTests("ja");
                long id = store.saveConfiguredHabit(0, "朝", "読書", "一行", "一頁", "一章", "time", 10, "分", "日本語のメモ");
                store.recordAmount(id, today, 10, "", false);
                int before = store.level(id, today);
                check(before > 0, "Fixture record saved");
                AppLanguage.pinForTests("en");
                Store.Habit habit = store.habits().get(0);
                check("読書".equals(habit.goal()) && "朝".equals(habit.cue()), "Habit text unchanged after switching to English");
                check("分".equals(store.metric(id).unit()) && store.level(id, today) == before, "Stored unit and record unchanged");
                JSONObject english = ReportData.snapshot(store, habit, today, reports);
                check("en".equals(english.getString("language")) && ReportData.english(english), "English snapshot records its language");
                String enInstructions = ReportData.request(english).getString("instructions");
                check(enInstructions.contains("Write all report text in English"), "English prompt is sent in English");
                AppLanguage.pinForTests("ja");
                JSONObject japanese = ReportData.snapshot(store, habit, today, reports);
                check("ja".equals(japanese.getString("language")) && !ReportData.english(japanese), "Japanese snapshot records its language");
                check(!ReportData.request(japanese).getString("instructions").contains("Write all report text in English"), "Japanese prompt is unchanged");
            }

            // English text is longer than Japanese: the same character limits would reject it, the English scale accepts it.
            String line = "x".repeat(ReportDetail.STANDARD.headline * 2);
            JSONObject report = new JSONObject().put("headline", line)
                .put("insights", new org.json.JSONArray().put(new JSONObject().put("title", "Insight").put("detail", "Detail")))
                .put("actions", new org.json.JSONArray().put(new JSONObject().put("title", "Act").put("step", "Step").put("effect", "Effect").put("cue", "")))
                .put("lenses", new org.json.JSONArray().put(new JSONObject().put("name", "Lens").put("detail", "Detail").put("source_id", "none")))
                .put("limits", new org.json.JSONArray().put("Limit"));
            boolean strictRejected = false;
            try { ReportData.validate(report, ReportDetail.STANDARD, 1.0, false); } catch (org.json.JSONException expected) { strictRejected = true; }
            check(strictRejected, "Japanese limits reject a long headline");
            ReportData.validate(report, ReportDetail.STANDARD, 1.0, true);
            check(true, "English limits accept the same headline");
        } finally {
            AppLanguage.pinForTests("ja");
            context.deleteDatabase("language-qa.db");
            context.deleteDatabase("language-reports-qa.db");
        }
        return checks;
    }
}

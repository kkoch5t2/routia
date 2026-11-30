package app.routia;

import android.content.Context;
import android.content.Intent;
import android.database.sqlite.SQLiteDatabase;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

final class HabitBackupTest {
    private int checks;

    int run(Context context) throws IOException {
        String sourceName = "habit-backup-source-qa.db";
        String targetName = "habit-backup-target-qa.db";
        String rejectedName = "habit-backup-rejected-qa.db";
        String sourceReportsName = "habit-backup-source-reports-qa.db";
        String targetReportsName = "habit-backup-target-reports-qa.db";
        String rejectedReportsName = "habit-backup-rejected-reports-qa.db";
        try (Store source = new Store(context, sourceName);
             Store target = new Store(context, targetName);
             Store rejected = new Store(context, rejectedName);
             ReportStore sourceReports = new ReportStore(context, sourceReportsName);
             ReportStore targetReports = new ReportStore(context, targetReportsName);
             ReportStore rejectedReports = new ReportStore(context, rejectedReportsName)) {
            LocalDate today = LocalDate.now();
            LocalDate yesterday = today.minusDays(1);
            long timed = source.saveConfiguredHabit(0, "食後", "英語", "", "", "", "time", 15, "分", "ニュースを聞く");
            long checkHabit = source.saveConfiguredHabit(0, "朝", "読書", "一行", "一頁", "一章", "check", 0, "");
            SQLiteDatabase db = source.getWritableDatabase();
            db.execSQL("UPDATE habits SET created=? WHERE id=?", new Object[]{yesterday.toString(), timed});
            db.execSQL("INSERT INTO tickets(habit_id,day,used_on) VALUES(?,?,?)",
                new Object[]{timed, yesterday.toString(), today.toString()});
            source.recordAmount(timed, today, 2.5, "英語\n\"復習\" ☕", false);
            source.record(checkHabit, today, Rules.FULL, false);
            source.completeTimedSession(source.newSession(timed), 120);
            source.finishSession(source.newSession(timed), 30, false);
            source.newSession(timed);
            db.execSQL("INSERT INTO pledges(habit_id,goal,week,day,reason,yen) VALUES(?,?,?,?,?,?)",
                new Object[]{timed, "英語", today.toString(), today.toString(), "検証", 100});

            long sentAt = System.currentTimeMillis();
            long done = sourceReports.enqueue(timed, "2026-11-09", "英語", "{\"facts\":1}");
            sourceReports.finish(done, "complete", "{\"headline\":\"保存済みレビュー\"}", "", 4.5);
            sourceReports.getWritableDatabase().execSQL("UPDATE reports SET reserved=?,sent_at=?,model=?,budget=?,detail=?,notified=0 WHERE id=?",
                new Object[]{6.0, sentAt, "gpt-6-luna", 150, "brief", done});
            long unfinished = sourceReports.enqueue(timed, "2026-11-16", "未送信の目標", "{}");
            long stopped = sourceReports.enqueue(timed, "2026-11-23", "停止した目標", "{}");
            sourceReports.finish(stopped, "stopped", "", "不明", 3);

            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            HabitBackup.write(source, sourceReports, buffer);
            String backup = new String(buffer.toByteArray(), StandardCharsets.UTF_8);
            check(!backup.contains("pledges") && !backup.contains("api_key"), "private settings and pledges are not exported");
            check(backup.contains("保存済みレビュー") && !backup.contains("未送信の目標") && !backup.contains("停止した目標"),
                "only completed reviews are exported, never queued or stopped work");
            check(unfinished > 0 && stopped > 0, "unfinished fixtures exist");
            check(HabitBackup.createDocument(today).getAction().equals(Intent.ACTION_CREATE_DOCUMENT)
                && HabitBackup.openDocument().getAction().equals(Intent.ACTION_OPEN_DOCUMENT), "uses the local Android document picker");

            long old = target.save(0, "", "削除済み", "", 21, 0, false);
            target.delete(old);
            check(restore(target, targetReports, backup) == 2, "two habits restored");
            long imported = target.habits().get(0).id();
            List<ReportStore.Item> savedReviews = targetReports.all(imported);
            check(savedReviews.size() == 1 && targetReports.all(importedHabitOther(target, imported)).isEmpty(), "one review restored under the new habit ID");
            ReportStore.Item review = savedReviews.get(0);
            check(review.state().equals("complete") && review.result().equals("{\"headline\":\"保存済みレビュー\"}") && review.snapshot().equals("{\"facts\":1}")
                && review.week().equals("2026-11-09") && review.goal().equals("英語") && review.model().equals("gpt-6-luna")
                && review.budget() == 150 && review.detail().equals("brief") && review.estimated() == 4.5, "review content and metadata survive");
            check(review.notified() && review.completedAt() > 0 && targetReports.next(true) == null, "restored review raises no notice and queues no paid work");
            check(targetReports.monthUsed(LocalDate.now(), java.time.ZoneId.systemDefault()).compareTo(new java.math.BigDecimal("4.5")) == 0,
                "restored review still counts toward this month's cap");
            long importedCheck = target.habits().get(1).id();
            check(imported != timed && target.habit(imported).created().equals(yesterday), "new IDs retain original creation dates");
            check(target.metric(imported).equals(source.metric(timed)) && target.description(imported).equals("ニュースを聞く"), "habit settings restored");
            check(target.entry(imported, today).equals(source.entry(timed, today)), "record, numeric amount and multilingual notes survive");
            check(target.entry(importedCheck, today).amount() == null && target.level(importedCheck, today) == Rules.FULL
                && target.goals(importedCheck).equals(source.goals(checkHabit)), "legacy-style null amount and check criteria survive");
            check(target.focused(imported, today, today) == 120 && target.pledges().isEmpty(), "only completed focus sessions restored");
            check(target.ticket(imported, yesterday), "ticket state restored");
            try {
                restore(target, targetReports, backup);
                throw new AssertionError("restore overwrote existing habits");
            } catch (HabitBackup.ExistingHabits expected) {
                check(target.habits().size() == 2 && target.level(imported, today) == Rules.MINIMUM, "repeated restore leaves data intact");
            }
            reject(rejected, rejectedReports, backup.substring(0, backup.length() - 1));
            reject(rejected, rejectedReports, backup.replace("\"version\":2", "\"version\":3"));
            reject(rejected, rejectedReports, backup.replace("\"records\":[[" + timed, "\"records\":[[999999"));
            reject(rejected, rejectedReports, backup + " {}");
            reject(rejected, rejectedReports, backup.replace("{\\\"headline\\\"", "not json {\\\"headline\\\""));
            reject(rejected, rejectedReports, backup.replace("\"reports\":[[" + timed, "\"reports\":[[999999"));
            check(restore(rejected, rejectedReports, backup) == 2 && rejectedReports.all(rejected.habits().get(0).id()).size() == 1, "valid restore works after a failed attempt");
            // A version 1 file (habits only, saved before reviews were included) still restores.
            Store legacy = new Store(context, "habit-backup-legacy-qa.db");
            ReportStore legacyReports = new ReportStore(context, "habit-backup-legacy-reports-qa.db");
            try {
                String v1 = backup.substring(0, backup.lastIndexOf(",\"reports\":")).replace("\"version\":2", "\"version\":1") + "}";
                check(restore(legacy, legacyReports, v1) == 2 && legacyReports.all(legacy.habits().get(0).id()).isEmpty(), "habit-only version 1 backups still restore");
            } finally {
                legacyReports.close();
                legacy.close();
                context.deleteDatabase("habit-backup-legacy-qa.db");
                context.deleteDatabase("habit-backup-legacy-reports-qa.db");
            }
        } finally {
            context.deleteDatabase(sourceName);
            context.deleteDatabase(targetName);
            context.deleteDatabase(rejectedName);
            context.deleteDatabase(sourceReportsName);
            context.deleteDatabase(targetReportsName);
            context.deleteDatabase(rejectedReportsName);
        }
        return checks;
    }

    private int restore(Store target, ReportStore reports, String text) throws IOException {
        return HabitBackup.restore(target, reports, new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8)));
    }

    private static long importedHabitOther(Store target, long imported) {
        for (Store.Habit habit : target.habits()) if (habit.id() != imported) return habit.id();
        throw new AssertionError("second habit missing");
    }

    private void reject(Store target, ReportStore reports, String text) throws IOException {
        try {
            restore(target, reports, text);
            throw new AssertionError("invalid backup was accepted");
        } catch (HabitBackup.InvalidBackup expected) {
            check(target.habits().isEmpty(), "invalid backup rolls back the whole transaction");
            check(reports.all(1).isEmpty() && reports.all(2).isEmpty(), "invalid backup leaves no reviews behind");
        }
    }

    private void check(boolean passed, String message) {
        if (!passed) throw new AssertionError(message);
        checks++;
    }
}

package app.routia;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.IntConsumer;

/** Settings-tab CSV export and device-migration backup/restore, split out of MainActivity without behavior changes. */
final class HabitDataTransfer {
    private static final int CREATE_HISTORY_CSV = 201;
    private static final int CREATE_HABIT_BACKUP = 202;
    private static final int RESTORE_HABIT_BACKUP = 203;
    private static final AtomicBoolean BACKUP_IN_PROGRESS = new AtomicBoolean();
    private final MainActivity activity;
    private long historyCsvHabitId;
    private HabitHistoryCsv.Period historyCsvPeriod = HabitHistoryCsv.Period.ALL;
    private HabitHistoryCsv.Selection pendingHistoryCsv;
    private AlertDialog historyCsvConfirmDialog;

    HabitDataTransfer(MainActivity activity) {
        this.activity = activity;
    }

    void restoreState(Bundle b) {
        historyCsvHabitId = b.getLong("history_csv_habit");
        historyCsvPeriod = HabitHistoryCsv.Period.valueOf(b.getString("history_csv_period","ALL"));
        pendingHistoryCsv = HabitHistoryCsv.Selection.restore(b.getBundle("history_csv_pending"));
    }

    void saveState(Bundle b) {
        b.putLong("history_csv_habit",historyCsvHabitId);
        b.putString("history_csv_period",historyCsvPeriod.name());
        if (pendingHistoryCsv != null) b.putBundle("history_csv_pending",pendingHistoryCsv.saveState());
    }

    void dismissDialogs() {
        if (historyCsvConfirmDialog != null) historyCsvConfirmDialog.dismiss();
    }

    /** Adds the CSV export card followed by the backup card to the settings tab. */
    void addSettings(LinearLayout content) {
        historyCsvSettings(content);
        LinearLayout backup = activity.card(content);
        backup.addView(activity.text(S.s(R.string.habit_data_transfer_001), 20, activity.INK, true));
        activity.space(backup, 10);
        activity.sub(backup, S.s(R.string.habit_data_transfer_002));
        activity.space(backup, 8);
        activity.sub(backup, lastBackupLabel());
        activity.space(backup, 14);
        backup.addView(activity.button(S.s(R.string.habit_data_transfer_003), false,
            () -> pickBackupFile(HabitBackup.createDocument(LocalDate.now()), CREATE_HABIT_BACKUP)));
        activity.space(backup, 8);
        backup.addView(activity.button(S.s(R.string.habit_data_transfer_004), false, this::confirmBackupRestore));
    }

    private static final String BACKUP_PREFS = "routia_backup", LAST_SAVED = "last_saved";

    /** The day a backup file was last written from this device, or a reminder to make one. */
    private String lastBackupLabel() {
        String saved = activity.getSharedPreferences(BACKUP_PREFS, Context.MODE_PRIVATE).getString(LAST_SAVED, "");
        try {
            if (!saved.isEmpty()) return S.f(R.string.habit_data_transfer_last_backup, LocalDate.parse(saved).format(java.time.format.DateTimeFormatter.ofPattern("yyyy/MM/dd")));
        } catch (java.time.DateTimeException ignored) { /* Treated as never saved. */ }
        return S.s(R.string.habit_data_transfer_005);
    }

    private void historyCsvSettings(LinearLayout content) {
        LinearLayout card = activity.card(content);
        card.addView(activity.text(S.s(R.string.habit_data_transfer_006),20,activity.INK,true));
        activity.space(card,10);
        activity.sub(card,S.s(R.string.habit_data_transfer_007));
        activity.space(card,14);
        List<Store.Habit> habits = activity.store.habits();
        String[] names = new String[habits.size() + 1];
        names[0] = S.s(R.string.habit_data_transfer_008);
        int selected = 0;
        for (int at = 0; at < habits.size(); at++) {
            Store.Habit habit = habits.get(at);
            names[at + 1] = habit.goal();
            if (habit.id() == historyCsvHabitId) selected = at + 1;
        }
        if (selected == 0) historyCsvHabitId = 0;
        csvSelector(card,S.s(R.string.habit_data_transfer_009),names,selected,
            position -> historyCsvHabitId = position == 0 ? 0 : habits.get(position - 1).id());
        activity.space(card,10);

        HabitHistoryCsv.Period[] periods = HabitHistoryCsv.Period.values();
        String[] periodLabels = new String[periods.length];
        for (int at = 0; at < periods.length; at++) periodLabels[at] = periods[at].label();
        csvSelector(card,S.s(R.string.habit_data_transfer_010),periodLabels,historyCsvPeriod.ordinal(),
            position -> historyCsvPeriod = periods[position]);
        activity.space(card,14);
        card.addView(activity.button(S.s(R.string.habit_data_transfer_011),false,this::confirmHistoryCsv));
    }

    private void csvSelector(LinearLayout parent,String label,String[] labels,int selected,IntConsumer select) {
        Spinner spinner = new Spinner(activity,Spinner.MODE_DIALOG);
        spinner.setId(View.generateViewId());
        spinner.setMinimumHeight(activity.dp(48));
        spinner.setPrompt(label);
        TextView caption = activity.text(label,13,activity.INK,true);
        caption.setLabelFor(spinner.getId());
        parent.addView(caption);
        spinner.setAdapter(new ArrayAdapter<>(activity,android.R.layout.simple_spinner_dropdown_item,labels));
        spinner.setSelection(selected);
        spinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> view, View item, int position, long id) {
                if (view.isAttachedToWindow()) select.accept(position);
            }
            @Override public void onNothingSelected(AdapterView<?> view) {}
        });
        parent.addView(spinner,new LinearLayout.LayoutParams(-1,-2));
    }

    private void confirmHistoryCsv() {
        HabitHistoryCsv.Selection selection = new HabitHistoryCsv.Selection(
            historyCsvHabitId,historyCsvPeriod,LocalDate.now());
        String habitName = S.s(R.string.habit_data_transfer_008);
        if (selection.habitId() != 0) {
            Store.Habit habit = activity.store.habit(selection.habitId());
            if (habit == null) {
                Toast.makeText(activity,S.s(R.string.habit_data_transfer_012),Toast.LENGTH_LONG).show();
                return;
            }
            habitName = habit.goal();
        }

        long count;
        try {
            count = activity.store.countHistoryCsv(selection);
        } catch (android.database.sqlite.SQLiteException failure) {
            Toast.makeText(activity,S.s(R.string.habit_data_transfer_013),Toast.LENGTH_LONG).show();
            return;
        }
        String message = habitName + " · " + selection.period().label() + "\n\n" + S.p(R.plurals.habit_data_transfer_export_count, count, count);
        if (count == 0) message += S.s(R.string.habit_data_transfer_014);
        historyCsvConfirmDialog = new AlertDialog.Builder(activity)
            .setTitle(S.s(R.string.habit_data_transfer_015))
            .setMessage(message)
            .setNegativeButton(S.s(R.string.habit_data_transfer_016),null)
            .setPositiveButton(S.s(R.string.habit_data_transfer_017),(dialog,which) -> exportHistoryCsv(selection))
            .create();
        historyCsvConfirmDialog.setOnDismissListener(dialog -> historyCsvConfirmDialog = null);
        historyCsvConfirmDialog.show();
    }

    private void exportHistoryCsv(HabitHistoryCsv.Selection selection) {
        pendingHistoryCsv = selection;
        try {
            activity.startActivityForResult(HabitHistoryCsv.createDocumentIntent(selection.date()), CREATE_HISTORY_CSV);
        } catch (ActivityNotFoundException unavailable) {
            pendingHistoryCsv = null;
            Toast.makeText(activity,S.s(R.string.habit_data_transfer_018),Toast.LENGTH_LONG).show();
        }
    }

    private void confirmBackupRestore() {
        if (activity.store.hasHabits()) {
            Toast.makeText(activity, S.s(R.string.habit_data_transfer_019), Toast.LENGTH_LONG).show();
            return;
        }
        Ui.show(Ui.sheet(activity, "", S.s(R.string.habit_data_transfer_020),
            S.s(R.string.habit_data_transfer_021),
            S.s(R.string.habit_data_transfer_022), () -> pickBackupFile(HabitBackup.openDocument(), RESTORE_HABIT_BACKUP)), activity);
    }

    private void pickBackupFile(Intent picker, int request) {
        if (BACKUP_IN_PROGRESS.get()) {
            Toast.makeText(activity, S.s(R.string.habit_data_transfer_023), Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            activity.startActivityForResult(picker, request);
        } catch (ActivityNotFoundException unavailable) {
            Toast.makeText(activity, S.s(R.string.habit_data_transfer_024), Toast.LENGTH_LONG).show();
        }
    }

    private void handleBackupFile(boolean restore, Uri file) {
        if (file == null) {
            Toast.makeText(activity, S.s(R.string.habit_data_transfer_025), Toast.LENGTH_LONG).show();
            return;
        }
        if (!BACKUP_IN_PROGRESS.compareAndSet(false, true)) {
            Toast.makeText(activity, S.s(R.string.habit_data_transfer_023), Toast.LENGTH_SHORT).show();
            return;
        }
        Context app = activity.getApplicationContext();
        new Thread(() -> {
            String message;
            try {
                if (restore) {
                    int count = HabitBackup.load(app, file);
                    message = count == 0 ? S.s(R.string.habit_data_transfer_026) : S.p(R.plurals.habit_data_transfer_restored, count, count);
                    if (count > 0) {
                        try {
                            WidgetRefresh.refresh(app, true);
                        } catch (RuntimeException refreshFailed) {
                            android.util.Log.w("RoutiaBackup", "Refresh failed: " + refreshFailed.getClass().getSimpleName());
                        }
                        app.sendBroadcast(new Intent("app.routia.CHANGED").setPackage(app.getPackageName()),
                            app.getPackageName() + ".INTERNAL");
                    }
                } else {
                    HabitBackup.save(app, file);
                    app.getSharedPreferences(BACKUP_PREFS, Context.MODE_PRIVATE).edit().putString(LAST_SAVED, LocalDate.now().toString()).apply();
                    message = S.s(R.string.habit_data_transfer_027);
                }
            } catch (HabitBackup.ExistingHabits existing) {
                message = S.s(R.string.habit_data_transfer_019);
            } catch (HabitBackup.InvalidBackup invalid) {
                message = S.s(R.string.habit_data_transfer_028);
            } catch (IOException | RuntimeException failed) {
                message = restore ? S.s(R.string.habit_data_transfer_029)
                    : S.s(R.string.habit_data_transfer_030);
            } finally {
                BACKUP_IN_PROGRESS.set(false);
            }
            String result = message;
            new Handler(Looper.getMainLooper()).post(() -> {
                Toast.makeText(app, result, Toast.LENGTH_LONG).show();
                if (!restore && result.startsWith(S.s(R.string.habit_data_transfer_031))) activity.render();
            });
        }, "routia-habit-backup").start();
    }

    /** Handles a document picker result started by this helper; other request codes are ignored. */
    void onActivityResult(int requestCode,int resultCode,Intent data) {
        if (requestCode == CREATE_HABIT_BACKUP || requestCode == RESTORE_HABIT_BACKUP) {
            if (resultCode == Activity.RESULT_OK) handleBackupFile(requestCode == RESTORE_HABIT_BACKUP,
                data == null ? null : data.getData());
            return;
        }
        if (requestCode != CREATE_HISTORY_CSV) return;
        HabitHistoryCsv.Selection selection = pendingHistoryCsv;
        pendingHistoryCsv = null;
        if (resultCode != Activity.RESULT_OK) return;
        if (selection == null || data == null || data.getData() == null) {
            Toast.makeText(activity,S.s(R.string.habit_data_transfer_032),Toast.LENGTH_LONG).show();
            return;
        }
        Context app = activity.getApplicationContext();
        Uri destination = data.getData();
        new Thread(() -> {
            boolean saved = HabitHistoryCsv.save(app,destination,selection);
            new Handler(Looper.getMainLooper()).post(() -> Toast.makeText(app,
                saved ? S.s(R.string.habit_data_transfer_033) : S.s(R.string.habit_data_transfer_034),
                Toast.LENGTH_LONG).show());
        },"routia-history-export").start();
    }
}

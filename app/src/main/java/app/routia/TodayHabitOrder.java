package app.routia;

import android.app.Dialog;
import android.content.Context;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;

/** Today-tab habit ordering and its reorder dialog, split out of MainActivity without behavior changes. */
final class TodayHabitOrder {
    private static final String TODAY_HABIT_ORDER = "today_habit_order";
    private final MainActivity activity;

    TodayHabitOrder(MainActivity activity) {
        this.activity = activity;
    }

    /** Returns habits in the saved Today-tab order; new or unknown habits keep their store order at the end. */
    List<Store.Habit> habits() {
        Map<String, Store.Habit> remaining = new LinkedHashMap<>();
        for (Store.Habit habit : activity.store.habits()) remaining.put(Long.toString(habit.id()), habit);

        List<Store.Habit> ordered = new ArrayList<>();
        String saved = activity.getPreferences(Context.MODE_PRIVATE).getString(TODAY_HABIT_ORDER, "");
        for (String id : saved.split(",")) {
            Store.Habit habit = remaining.remove(id);
            if (habit != null) ordered.add(habit);
        }
        ordered.addAll(remaining.values());
        return ordered;
    }

    void edit() {
        List<Store.Habit> draft = habits();
        if (draft.size() < 2) return;
        LinearLayout form = activity.column();
        activity.sub(form, S.s(R.string.today_habit_order_001));
        activity.space(form, 10);
        List<TextView> names = new ArrayList<>();
        List<TextView> upButtons = new ArrayList<>();
        List<TextView> downButtons = new ArrayList<>();
        Runnable refresh = () -> {
            for (int index = 0; index < draft.size(); index++) {
                String name = draft.get(index).goal();
                names.get(index).setText(name);
                upButtons.get(index).setContentDescription(S.f(R.string.today_habit_order_up, index + 1, name));
                downButtons.get(index).setContentDescription(S.f(R.string.today_habit_order_down, index + 1, name));
            }
        };
        for (int index = 0; index < draft.size(); index++) {
            int position = index;
            LinearLayout line = activity.row();
            TextView name = activity.text("", 16, activity.INK, true);
            line.addView(name, new LinearLayout.LayoutParams(0, -2, 1));
            names.add(name);
            TextView up = activity.button("↑", false, () -> {
                Collections.swap(draft, position, position - 1);
                refresh.run();
            });
            TextView down = activity.button("↓", false, () -> {
                Collections.swap(draft, position, position + 1);
                refresh.run();
            });
            up.setEnabled(index > 0);
            down.setEnabled(index < draft.size() - 1);
            up.setAlpha(up.isEnabled() ? 1f : .4f);
            down.setAlpha(down.isEnabled() ? 1f : .4f);
            for (TextView arrow : new TextView[]{up, down}) {
                arrow.setPadding(0, 0, 0, 0);
                LinearLayout.LayoutParams slot = new LinearLayout.LayoutParams(activity.dp(48), -2);
                slot.leftMargin = activity.dp(6);
                line.addView(arrow, slot);
            }
            upButtons.add(up);
            downButtons.add(down);
            form.addView(line);
            activity.space(form, 8);
        }
        refresh.run();
        Dialog[] dialog = {null};
        dialog[0] = activity.formDialog("", S.s(R.string.today_habit_order_002), form, S.s(R.string.today_habit_order_003), () -> {
            StringJoiner ids = new StringJoiner(",");
            for (Store.Habit habit : draft) ids.add(Long.toString(habit.id()));
            activity.getPreferences(Context.MODE_PRIVATE).edit().putString(TODAY_HABIT_ORDER, ids.toString()).apply();
            dialog[0].dismiss();
            activity.render();
        });
        Ui.show(dialog[0], activity);
    }
}

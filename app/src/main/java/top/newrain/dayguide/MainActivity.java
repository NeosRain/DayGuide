package top.newrain.dayguide;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputFilter;
import android.view.*;
import android.widget.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public final class MainActivity extends Activity {
    private static final int INK = 0xff172f2a, GREEN = 0xff16594f, MUTED = 0xff526761;
    private static final int WHITE = 0xffffffff, MINT = 0xffe1eee6, LIME = 0xffe1f59e;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("M 月 d 日", Locale.CHINA);
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm");
    private static final String WEEK = "一二三四五六日";
    private Schedule plan;
    private LocalDate day;
    private LinearLayout page;
    private ScrollView scroll;
    private boolean settings;
    private LocalDate lastToday = LocalDate.now();
    private final SharedPreferences.OnSharedPreferenceChangeListener refresh = (prefs, key) ->
            getWindow().getDecorView().post(this::render);
    private final BroadcastReceiver midnight = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            if (settings && Intent.ACTION_TIME_TICK.equals(intent.getAction())) return;
            moveToTodayIfNeeded();
            render();
        }
    };

    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        plan = new Schedule(this);
        day = plan.template.clamp(LocalDate.now());
        if (saved == null) chooseDate(getIntent());
        else {
            day = plan.template.clamp(LocalDate.parse(saved.getString("day")));
            settings = saved.getBoolean("settings");
        }
        scroll = new ScrollView(this);
        page = column();
        scroll.setOnApplyWindowInsetsListener((v, window) -> {
            android.graphics.Insets insets = window.getInsets(WindowInsets.Type.systemBars()
                    | WindowInsets.Type.displayCutout());
            v.setPadding(insets.left + dp(18), insets.top + dp(12), insets.right + dp(18), insets.bottom + dp(24));
            return window;
        });
        scroll.addView(page);
        setContentView(scroll);
        Reminders.setup(this);
        if (saved == null && !getPreferences(0).getBoolean("welcomed", false)) {
            getPreferences(0).edit().putBoolean("welcomed", true).apply();
            if (Reminders.allowed(this)) Reminders.test(this);
            else requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 30);
        }
    }

    @Override public void onRequestPermissionsResult(int request, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(request, permissions, results);
        if (request == 30 && Reminders.allowed(this)) Reminders.test(this);
        render();
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        chooseDate(intent);
        settings = false;
        render();
    }

    private void chooseDate(Intent intent) {
        try {
            String arg = intent.getStringExtra("date");
            if (arg != null) day = plan.template.clamp(LocalDate.parse(arg));
        } catch (java.time.DateTimeException ignored) {
            day = plan.template.clamp(LocalDate.now());
        }
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        out.putString("day", day.toString());
        out.putBoolean("settings", settings);
        super.onSaveInstanceState(out);
    }

    private void moveToTodayIfNeeded() {
        LocalDate today = LocalDate.now();
        if (day.equals(plan.template.clamp(lastToday))) day = plan.template.clamp(today);
        lastToday = today;
    }

    @Override protected void onResume() {
        super.onResume();
        moveToTodayIfNeeded();
        getSharedPreferences("plan", 0).registerOnSharedPreferenceChangeListener(refresh);
        IntentFilter timeChanges = new IntentFilter(Intent.ACTION_DATE_CHANGED);
        timeChanges.addAction(Intent.ACTION_TIME_CHANGED);
        timeChanges.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        timeChanges.addAction(Intent.ACTION_TIME_TICK);
        registerReceiver(midnight, timeChanges, RECEIVER_NOT_EXPORTED);
        render();
    }

    @Override protected void onPause() {
        unregisterReceiver(midnight);
        getSharedPreferences("plan", 0).unregisterOnSharedPreferenceChangeListener(refresh);
        super.onPause();
    }

    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }

    private LinearLayout column() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        return box;
    }

    private void box(View view, int color, int radius, int x, int y) {
        GradientDrawable background = new GradientDrawable();
        background.setColor(color);
        background.setCornerRadius(dp(radius));
        view.setBackground(background);
        view.setPadding(dp(x), dp(y), dp(x), dp(y));
    }

    private LinearLayout row(LinearLayout parent) {
        LinearLayout line = new LinearLayout(this);
        line.setGravity(Gravity.CENTER_VERTICAL);
        parent.addView(line, -1, -2);
        return line;
    }

    private void gap(LinearLayout parent, int height) { parent.addView(new Space(this), -1, dp(height)); }

    private TextView text(LinearLayout parent, String value, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setLineSpacing(dp(1), 1.05f);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        parent.addView(t);
        return t;
    }

    private void stretch(View view) {
        view.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
    }

    private TextView button(LinearLayout parent, String value, int bg, int fg, Runnable tap) {
        TextView b = text(parent, value, 14, fg, true);
        box(b, bg, 18, 12, 8);
        b.setMinHeight(dp(42));
        b.setGravity(Gravity.CENTER);
        b.setOnClickListener(v -> tap.run());
        return b;
    }

    private void openDay(LocalDate date) {
        day = plan.template.clamp(date);
        settings = false;
        render();
        scroll.scrollTo(0, 0);
    }

    private void render() {
        page.removeAllViews();
        LinearLayout head = row(page);
        stretch(text(head, settings ? "提醒设置" : "牵引日程", 24, INK, true));
        if (!settings) button(head, "今天", 0, GREEN, () -> openDay(LocalDate.now()));
        button(head, settings ? "返回日程" : "设置", MINT, GREEN, () -> {
            settings = !settings;
            render();
            scroll.scrollTo(0, 0);
        });
        gap(page, 14);
        if (!Reminders.allowed(this)) {
            button(page, "系统通知未开启 · 点此检查", 0xffffedce, INK, this::notifications);
            gap(page, 10);
        }
        if (settings) renderSettings();
        else renderDay();
    }

    private void renderDay() {
        LinearLayout hero = column();
        page.addView(hero, -1, -2);
        box(hero, GREEN, 22, 18, 14);
        LinearLayout heading = row(hero);
        String label = day.isAfter(LocalDate.now()) ? "预览" : day.equals(LocalDate.now()) ? "今天" : "回顾";
        String date = DATE.format(day) + "   周" + WEEK.charAt(day.getDayOfWeek().getValue() - 1);
        TextView dateButton = text(heading, date + "  ▾", 19, WHITE, true);
        stretch(dateButton);
        dateButton.setOnClickListener(v -> pickDate());
        button(heading, "‹", 0, WHITE, () -> openDay(day.minusWeeks(1))).setContentDescription("上一周");
        button(heading, "›", 0, WHITE, () -> openDay(day.plusWeeks(1))).setContentDescription("下一周");
        LocalDate monday = day.with(DayOfWeek.MONDAY);
        LinearLayout week = row(hero);
        int count = 0;
        for (int i = 0; i < 7; i++) {
            LocalDate dateInWeek = monday.plusDays(i);
            boolean valid = plan.template.clamp(dateInWeek).equals(dateInWeek);
            boolean selected = day.equals(dateInWeek);
            int completed = valid ? plan.total(dateInWeek) : 0;
            count += completed;
            TextView chip = text(week, WEEK.charAt(i) + "\n" + (valid ? dateInWeek.getDayOfMonth() : "·"),
                    14, selected ? INK : completed > 0 ? LIME : WHITE, true);
            chip.setGravity(Gravity.CENTER);
            box(chip, selected ? LIME : 0, 14, 0, 9);
            stretch(chip);
            if (valid) chip.setOnClickListener(v -> openDay(dateInWeek));
        }
        gap(hero, 12);
        text(hero, label + "  ·  " + plan.theme(day) + "    /    本周完成 " + count + " 件", 14, WHITE, false);
        gap(page, 15);
        LinearLayout line = row(page);
        stretch(text(line, "当天安排", 17, INK, true));
        text(line, plan.total(day) + " / 3", 15, GREEN, true);
        for (int i = 0; i < Schedule.COUNT; i++) card(i);
        gap(page, 14);
        text(page, "点日期切换月份，点任务文字改成自己的安排。", 13, MUTED, false);
    }

    private void card(int slot) {
        boolean done = plan.done(day, slot);
        boolean today = day.equals(LocalDate.now());
        gap(page, 10);
        LinearLayout card = column();
        page.addView(card, -1, -2);
        box(card, done ? MINT : WHITE, 20, 16, 12);
        LinearLayout top = row(card);
        String status = plan.enabled(slot) ? "" : " · 已静音";
        if (plan.later(day, slot) > System.currentTimeMillis()) {
            status = " · 已延到 " + CLOCK.format(Instant.ofEpochMilli(plan.later(day, slot)).atZone(ZoneId.systemDefault()));
        }
        stretch(text(top, plan.time(slot) + "   " + Schedule.NAMES[slot] + status, 13, GREEN, true));
        if (today && !done && plan.enabled(slot) && Reminders.canDelay(day)
                && plan.trigger(day, slot) <= System.currentTimeMillis()) {
            button(top, "稍后", 0, GREEN, () -> {
                plan.postpone(day, slot);
                update(slot);
                toast("10 分钟后再提醒");
            });
        }
        if (!day.isAfter(LocalDate.now())) {
            button(top, done ? "已完成 ✓" : "完成", done ? WHITE : GREEN, done ? GREEN : WHITE, () -> {
                plan.complete(day, slot, !done);
                update(slot);
            });
        } else button(top, "改任务", MINT, GREEN, () -> editTask(slot));
        text(card, plan.title(day, slot), 18, INK, true);
        gap(card, 5);
        text(card, plan.hint(day, slot), 15, MUTED, false);
        card.setOnClickListener(v -> editTask(slot));
    }

    private void update(int slot) {
        if (day.equals(LocalDate.now())) Reminders.dismiss(this, slot);
        Reminders.schedule(this, plan, slot);
        render();
    }

    private void editTask(int slot) {
        EditText field = new EditText(this);
        field.setFilters(new InputFilter[]{new InputFilter.LengthFilter(100)});
        field.setText(plan.title(day, slot));
        field.selectAll();
        new AlertDialog.Builder(this).setTitle(DATE.format(day) + "  " + plan.time(slot))
                .setView(field).setMessage("给自己留一句马上能做的事，仅修改选中日期。")
                .setNegativeButton("取消", null)
                .setNeutralButton("恢复默认", (d, w) -> { plan.rename(day, slot, ""); update(slot); })
                .setPositiveButton("保存", (d, w) -> { plan.rename(day, slot, field.getText().toString().trim()); update(slot); })
                .show();
    }

    private void pickDate() {
        DatePickerDialog dialog = new DatePickerDialog(this, (picker, y, m, d) -> openDay(LocalDate.of(y, m + 1, d)),
                day.getYear(), day.getMonthValue() - 1, day.getDayOfMonth());
        dialog.getDatePicker().setMinDate(plan.template.first.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli());
        dialog.getDatePicker().setMaxDate(plan.template.last.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli());
        dialog.show();
    }

    private void renderSettings() {
        text(page, "每日时段", 18, INK, true);
        text(page, "点时间调整每天的提醒，关掉开关仍能查看日程。", 14, MUTED, false);
        for (int i = 0; i < Schedule.COUNT; i++) slotSettings(i);
        gap(page, 20);
        boolean exact = getSystemService(AlarmManager.class).canScheduleExactAlarms();
        text(page, exact ? "已启用精确定时" : "当前为非精确定时，通知可能推迟", 16, INK, true);
        String range = plan.template.repeatsWeekly() ? "按星期循环，每日任务可单独调整"
                : plan.template.first + " 至 " + plan.template.last;
        text(page, range + "。跟随手机本地时间，记录只保存在本机。", 14, MUTED, false);
        gap(page, 16);
        button(page, "发送测试提醒", GREEN, WHITE, () -> {
            if (!Reminders.allowed(this)) notifications();
            else { Reminders.test(this); toast("约 7 秒后发出测试提醒"); }
        });
        gap(page, 10);
        button(page, "系统通知设置", MINT, GREEN, this::notifications);
    }

    private void slotSettings(int slot) {
        gap(page, 14);
        LinearLayout line = row(page);
        box(line, WHITE, 16, 12, 12);
        stretch(text(line, Schedule.NAMES[slot], 16, INK, true));
        button(line, plan.time(slot), MINT, GREEN, () -> {
            LocalTime current = LocalTime.parse(plan.time(slot));
            new TimePickerDialog(this, (picker, hour, minute) -> {
                plan.changeTime(slot, hour, minute);
                Reminders.schedule(this, plan, slot);
                render();
            }, current.getHour(), current.getMinute(), true).show();
        });
        Switch toggle = new Switch(this);
        toggle.setPadding(dp(14), 0, 0, 0);
        toggle.setChecked(plan.enabled(slot));
        toggle.setContentDescription(Schedule.NAMES[slot]);
        toggle.setOnCheckedChangeListener((button, enabled) -> {
            plan.enable(slot, enabled);
            Reminders.schedule(this, plan, slot);
        });
        line.addView(toggle);
    }

    private void notifications() {
        startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName()));
    }

    private void toast(String value) { Toast.makeText(this, value, Toast.LENGTH_SHORT).show(); }
}

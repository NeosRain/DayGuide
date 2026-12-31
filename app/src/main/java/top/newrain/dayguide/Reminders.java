package top.newrain.dayguide;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import java.time.LocalDate;

public final class Reminders extends BroadcastReceiver {
    static final String CHANNEL = "daily";
    private static final String SHOW = "show";
    private static final String DONE = "done";
    private static final String LATER = "later";
    private static final String TEST = "test";
    private static final int FLAGS = PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT;

    static void setup(Context context) {
        NotificationManager nm = context.getSystemService(NotificationManager.class);
        NotificationChannel channel = new NotificationChannel(CHANNEL, "每日引导", NotificationManager.IMPORTANCE_HIGH);
        channel.setDescription("按时提醒当天的学习、行动和晚间收尾");
        nm.createNotificationChannel(channel);
        Schedule plan = new Schedule(context);
        for (int slot = 0; slot < Schedule.COUNT; slot++) schedule(context, plan, slot);
    }

    static boolean allowed(Context context) {
        NotificationManager nm = context.getSystemService(NotificationManager.class);
        NotificationChannel channel = nm.getNotificationChannel(CHANNEL);
        return nm.areNotificationsEnabled() && channel != null
                && channel.getImportance() != NotificationManager.IMPORTANCE_NONE;
    }

    private static PendingIntent action(Context context, String action, LocalDate day, int slot) {
        Intent intent = new Intent(context, Reminders.class).setAction(action)
                .putExtra("slot", slot).putExtra("day", day.toString());
        return PendingIntent.getBroadcast(context, slot, intent, FLAGS);
    }

    private static void setAlarm(AlarmManager manager, long when, PendingIntent pending) {
        if (manager.canScheduleExactAlarms()) {
            try {
                manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, pending);
                return;
            } catch (SecurityException denied) {
                // Some devices can withdraw exact-alarm access between the check and registration.
            }
        }
        manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, pending);
    }

    static void schedule(Context context, Schedule plan, int slot) {
        AlarmManager manager = context.getSystemService(AlarmManager.class);
        LocalDate next = plan.next(slot, System.currentTimeMillis());
        if (next == null) {
            manager.cancel(action(context, SHOW, plan.template.first, slot));
            if (!plan.enabled(slot)) dismiss(context, slot);
            return;
        }
        setAlarm(manager, plan.trigger(next, slot), action(context, SHOW, next, slot));
    }

    static void test(Context context) {
        setAlarm(context.getSystemService(AlarmManager.class), System.currentTimeMillis() + 7000,
                action(context, TEST, LocalDate.now(), 45));
    }

    static void dismiss(Context context, int slot) {
        context.getSystemService(NotificationManager.class).cancel(100 + slot);
    }

    private static void show(Context context, Schedule plan, LocalDate day, int slot, boolean test) {
        if (!allowed(context)) return;
        Intent launch = new Intent(context, MainActivity.class).putExtra("date", day.toString());
        PendingIntent open = PendingIntent.getActivity(context, slot, launch, FLAGS);
        String title = test ? "牵引日程 · 提醒已就绪" : plan.title(day, slot);
        String hint = test ? "这是一次定时测试。点开查看日程，右上角可调整提醒时间。" : plan.hint(day, slot);
        Notification.Builder note = new Notification.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.route).setColor(0xff166455)
                .setContentIntent(open).setAutoCancel(true)
                .setContentTitle(title).setContentText(hint)
                .setStyle(new Notification.BigTextStyle().bigText(hint))
                .setCategory(Notification.CATEGORY_REMINDER)
                .setVisibility(Notification.VISIBILITY_PRIVATE)
                .setTimeoutAfter(test ? 180000 : 7200000);
        if (!test) {
            note.addAction(new Notification.Action.Builder(null, "已完成", action(context, DONE, day, slot)).build());
            if (canDelay(day)) {
                note.addAction(new Notification.Action.Builder(null, "10 分钟后", action(context, LATER, day, slot)).build());
            }
        }
        context.getSystemService(NotificationManager.class).notify(100 + slot, note.build());
    }

    static boolean canDelay(LocalDate day) {
        return java.time.LocalDateTime.now().plusMinutes(10).toLocalDate().equals(day);
    }

    @Override public void onReceive(Context context, Intent intent) {
        String type = intent.getAction();
        Schedule plan = new Schedule(context);
        if (TEST.equals(type)) {
            show(context, plan, plan.template.clamp(LocalDate.now()), 45, true);
            return;
        }
        if (!SHOW.equals(type) && !DONE.equals(type) && !LATER.equals(type)) {
            setup(context);
            return;
        }
        int slot = intent.getIntExtra("slot", -1);
        LocalDate day = LocalDate.parse(intent.getStringExtra("day"));
        if (SHOW.equals(type)) {
            long delay = System.currentTimeMillis() - plan.trigger(day, slot);
            if (delay >= 0 && delay < 3600000 && day.equals(LocalDate.now())
                    && plan.enabled(slot) && !plan.done(day, slot)) {
                show(context, plan, day, slot, false);
            }
        } else {
            if (DONE.equals(type)) plan.complete(day, slot, true);
            else if (canDelay(day) && !plan.done(day, slot)) plan.postpone(day, slot);
            dismiss(context, slot);
        }
        schedule(context, plan, slot);
    }
}

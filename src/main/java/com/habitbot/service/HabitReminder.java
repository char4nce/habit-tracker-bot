package com.habitbot.service;

import com.habitbot.model.Habit;
import com.habitbot.repository.HabitRepository;

import java.time.LocalTime;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class HabitReminder {
    private final Runnable task;
    private final ScheduledExecutorService timer = Executors.newSingleThreadScheduledExecutor();

    public HabitReminder(HabitRepository repository) {
        this.task = () -> remindPersonalHabits(repository);
    }

    public HabitReminder(StreakService streakService) {
        this.task = streakService::resetExpiredStreaks;
    }

    public void start() {
        timer.scheduleAtFixedRate(() -> {
            try {
                task.run();
            } catch (RuntimeException e) {
                System.err.println("Ошибка при выполнении напоминаний: " + e.getMessage());
            }
        }, 0, 1, TimeUnit.MINUTES);
    }

    private void remindPersonalHabits(HabitRepository repository) {
        LocalTime now = LocalTime.now();
        String currentTime = String.format("%02d:%02d", now.getHour(), now.getMinute());

        for (Habit h : repository.getAllHabits(0L)) {
            if (!h.isCompleted() && h.getReminderTime() != null && h.getReminderTime().equals(currentTime)) {
                System.out.println("\nПора выполнять привычку: " + h.getTitle());
                System.out.print("\nВведите команду > ");
            }
        }
    }

    public void stop() {
        timer.shutdown();
    }
}

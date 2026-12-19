package com.habitbot.service;

import com.habitbot.model.Habit;
import com.habitbot.model.SharedHabitInfo;
import com.habitbot.repository.PostgresStreakRepository;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

public class StreakService {
    private static final ZoneId STREAK_ZONE = ZoneId.of("Europe/Moscow");
    private final PostgresStreakRepository streakRepository;
    private final Clock clock;

    public StreakService(PostgresStreakRepository streakRepository) {
        this(streakRepository, Clock.system(STREAK_ZONE));
    }

    StreakService(PostgresStreakRepository streakRepository, Clock clock) {
        this.streakRepository = streakRepository;
        this.clock = clock;
    }

    public String createSharedHabit(Long chatId, Long userId, String displayName, String title) {
        if (title == null || title.isBlank()) {
            return "Укажи название привычки, например: /new_shared Зарядка утром";
        }
        Habit habit = streakRepository.createSharedHabit(chatId, userId, displayName, title.trim());
        return "🔥 Совместная привычка создана!\n" + "Название: «" + habit.getTitle() + "»\n" + "ID: #" + habit.getId() + "\n\n" + "Чтобы присоединиться, напишите:\n/join " + habit.getId();
    }

    public String joinHabit(Long chatId, Long habitId, Long userId, String displayName) {
        return streakRepository.joinHabit(chatId, habitId, userId, displayName);
    }

    public String markCompleted(Long chatId, Long habitId, Long userId, String displayName) {
        return streakRepository.markCompleted(chatId, habitId, userId, displayName, today());
    }

    public String getSharedHabits(Long chatId) {
        return formatHabits(chatId, "Совместные привычки:");
    }

    public String getStreaks(Long chatId) {
        return formatHabits(chatId, "🔥 Серии совместных привычек:");
    }

    public int resetExpiredStreaks() {
        return streakRepository.resetExpiredStreaks(today());
    }

    private LocalDate today() {
        return LocalDate.now(clock);
    }

    private String formatHabits(Long chatId, String heading) {
        List<SharedHabitInfo> habits = streakRepository.getSharedHabitsInfo(chatId, today());
        if (habits.isEmpty()) {
            return "Совместных привычек пока нет. Создай привычку через /new_shared <название>.";
        }

        StringBuilder text = new StringBuilder(heading);
        for (SharedHabitInfo habit : habits) {
            String item = "\n\n#" + habit.getHabitId() + " «" + habit.getTitle() + "»"
                    + "\nВыполнили сегодня: " + habit.getCompletedToday() + "/" + habit.getTotalParticipants()
                    + "\n🔥 Серия: " + habit.getStreak() + " дн.";
            text.append(item);
        }
        return text + "\n\nВступить: /join <id>\nОтметить: /done_shared <id>";
    }
}

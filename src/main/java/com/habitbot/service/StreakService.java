package com.habitbot.service;

import com.habitbot.model.Habit;
import com.habitbot.repository.PostgresStreakRepository;

public class StreakService {
    private final PostgresStreakRepository streakRepository;

    public StreakService(PostgresStreakRepository streakRepository) {
        this.streakRepository = streakRepository;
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
}
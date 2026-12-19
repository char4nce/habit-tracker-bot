package com.habitbot.model;

public class SharedHabitInfo {
    private final Long habitId;
    private final String title;
    private final int streak;
    private final long completedToday;
    private final long totalParticipants;

    public SharedHabitInfo(Long newHabitId, String newTitle, int newStreak, long newCompletedToday, long newTotalParticipants) {
        habitId = newHabitId;
        title = newTitle;
        streak = newStreak;
        completedToday = newCompletedToday;
        totalParticipants = newTotalParticipants;
    }

    public Long getHabitId() {
        return habitId;
    }

    public String getTitle() {
        return title;
    }

    public int getStreak() {
        return streak;
    }

    public long getCompletedToday() {
        return completedToday;
    }

    public long getTotalParticipants() {
        return totalParticipants;
    }
}
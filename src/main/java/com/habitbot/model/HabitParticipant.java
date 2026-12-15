package com.habitbot.model;

import jakarta.persistence.*;

@Entity
@Table(name = "habit_participants", uniqueConstraints = @UniqueConstraint(columnNames = {"habit_id", "user_id"})
)
public class HabitParticipant {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "habit_id", nullable = false)
    private Long habitId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "display_name", nullable = false)
    private String displayName;

    protected HabitParticipant() {
    }
    public HabitParticipant(Long newHabitId, Long newUserId, String newDisplayName) {
        habitId = newHabitId;
        userId = newUserId;
        displayName = newDisplayName;
    }

    public Long getId() { return id; }
    public Long getHabitId() { return habitId; }
    public Long getUserId() { return userId; }
    public String getDisplayName() { return displayName; }
}
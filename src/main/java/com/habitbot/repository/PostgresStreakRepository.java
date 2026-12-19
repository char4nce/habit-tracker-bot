package com.habitbot.repository;

import com.habitbot.model.Habit;
import com.habitbot.model.HabitParticipant;
import com.habitbot.model.HabitCompletion;
import com.habitbot.model.SharedHabitInfo;
import jakarta.persistence.LockModeType;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class PostgresStreakRepository {
    private final SessionFactory sessionFactory;

    public PostgresStreakRepository(SessionFactory sessionFactory) {
        this.sessionFactory = sessionFactory;
    }

    public Habit createSharedHabit(Long chatId, Long creatorId, String creatorName, String title) {
        Transaction tx = null;
        try (Session session = sessionFactory.openSession()) {
            tx = session.beginTransaction();

            Habit habit = new Habit(chatId, title, 1, "Совместные");
            habit.setShared(true);
            session.persist(habit);
            session.persist(new HabitParticipant(habit.getId(), creatorId, creatorName));

            tx.commit();
            return habit;
        } catch (Exception e) {
            if (tx != null && tx.isActive()) tx.rollback();
            throw new RuntimeException("Ошибка БД при создании совместной привычки", e);
        }
    }

    public String joinHabit(Long chatId, Long habitId, Long userId, String displayName) {
        Transaction tx = null;
        try (Session session = sessionFactory.openSession()) {
            tx = session.beginTransaction();

            Habit habit = session.get(Habit.class, habitId);
            if (habit == null || !habit.getChatId().equals(chatId) || !habit.isShared()) {
                return "Совместная привычка #" + habitId + " в этом чате не найдена.";
            }

            Long exists = session.createQuery("SELECT COUNT(p) FROM HabitParticipant p WHERE p.habitId = :hid AND p.userId = :uid",Long.class).setParameter("hid", habitId).setParameter("uid", userId).uniqueResult();

            if (exists != null && exists > 0) {
                return displayName + ", ты уже участвуешь в «" + habit.getTitle() + "».";
            }

            session.persist(new HabitParticipant(habitId, userId, displayName));
            tx.commit();
            return "✅ " + displayName + " присоединился к привычке «" + habit.getTitle() + "»!";
        } catch (Exception e) {
            if (tx != null && tx.isActive()) tx.rollback();
            return "Ошибка БД при вступлении в привычку.";
        }
    }
public String markCompleted(Long chatId, Long habitId, Long userId, String displayName, LocalDate today) {
        Transaction tx = null;
        try (Session session = sessionFactory.openSession()) {
            tx = session.beginTransaction();

            Habit habit = session.find(Habit.class, habitId, LockModeType.PESSIMISTIC_WRITE);
            if (habit == null || !habit.getChatId().equals(chatId) || !habit.isShared()) {
                return "Совместная привычка #" + habitId + " в этом чате не найдена.";
            }

            Long isParticipant = session.createQuery(
                    "SELECT COUNT(p) FROM HabitParticipant p WHERE p.habitId = :hid AND p.userId = :uid",
                    Long.class)
                    .setParameter("hid", habitId)
                    .setParameter("uid", userId)
                    .uniqueResult();

            if (isParticipant == null || isParticipant == 0) {
                return displayName + ", ты не участвуешь в привычке «" + habit.getTitle() + "». Сначала напиши /join " + habitId;
            }

            Long alreadyDone = session.createQuery(
                    "SELECT COUNT(c) FROM HabitCompletion c WHERE c.habitId = :hid AND c.userId = :uid AND c.completionDate = :date",
                    Long.class)
                    .setParameter("hid", habitId)
                    .setParameter("uid", userId)
                    .setParameter("date", today)
                    .uniqueResult();

            if (alreadyDone != null && alreadyDone > 0) {
                return displayName + ", ты уже отметил выполнение «" + habit.getTitle() + "» сегодня.";
            }

            session.persist(new HabitCompletion(habitId, userId, today));

            Long totalParticipants = session.createQuery(
                    "SELECT COUNT(p) FROM HabitParticipant p WHERE p.habitId = :hid",
                    Long.class)
                    .setParameter("hid", habitId)
                    .uniqueResult();

            Long completedToday = session.createQuery(
                    "SELECT COUNT(c) FROM HabitCompletion c WHERE c.habitId = :hid AND c.completionDate = :date",
                    Long.class)
                    .setParameter("hid", habitId)
                    .setParameter("date", today)
                    .uniqueResult();

            boolean streakIncreased = false;
            if (totalParticipants != null && completedToday != null && totalParticipants >= 2 && completedToday >= totalParticipants) {
                if (!today.equals(habit.getLastStreakDate())) {
                    if (today.minusDays(1).equals(habit.getLastStreakDate())) {
                        habit.incrementStreak(today);
                    } else {
                        habit.startStreak(today);
                    }
                    streakIncreased = true;
                }
            }

            tx.commit();

            if (streakIncreased) {
                return "Все участники выполнили «" + habit.getTitle() + "»! Текущая серия: " + habit.getStreak() + " дн.";
            }
            return displayName + " выполнил «" + habit.getTitle() + "» (" + completedToday + "/" + totalParticipants + ").";
        } catch (Exception e) {
            if (tx != null && tx.isActive()) {
                tx.rollback();
            }
            return "Ошибка БД при отметке выполнения.";
        }
    }

    public List<SharedHabitInfo> getSharedHabitsInfo(Long chatId, LocalDate today) {
        resetExpiredStreaks(today);

        try (Session session = sessionFactory.openSession()) {
            List<Habit> habits = session.createQuery(
                    "FROM Habit h WHERE h.chatId = :chatId AND h.shared = true ORDER BY h.id",
                    Habit.class)
                    .setParameter("chatId", chatId)
                    .list();

            List<SharedHabitInfo> result = new ArrayList<>();
            for (Habit habit : habits) {
                Long total = session.createQuery(
                        "SELECT COUNT(p) FROM HabitParticipant p WHERE p.habitId = :hid",
                        Long.class)
                        .setParameter("hid", habit.getId())
                        .uniqueResult();

                Long done = session.createQuery(
                        "SELECT COUNT(c) FROM HabitCompletion c WHERE c.habitId = :hid AND c.completionDate = :date",
                        Long.class)
                        .setParameter("hid", habit.getId())
                        .setParameter("date", today)
                        .uniqueResult();

                long totalCount = 0L;
                if (total != null) {
                    totalCount = total;
                }

                long doneCount = 0L;
                if (done != null) {
                    doneCount = done;
                }

                result.add(new SharedHabitInfo(
                        habit.getId(),
                        habit.getTitle(),
                        habit.getStreak(),
                        doneCount,
                        totalCount
                ));
            }
            return result;
        }
    }

    public int resetExpiredStreaks(LocalDate today) {
        Transaction tx = null;
        try (Session session = sessionFactory.openSession()) {
            tx = session.beginTransaction();

            LocalDate yesterday = today.minusDays(1);
            int updated = session.createMutationQuery(
                    "UPDATE Habit h SET h.streak = 0 WHERE h.shared = true AND h.streak > 0 AND (h.lastStreakDate IS NULL OR h.lastStreakDate < :yesterday)")
                    .setParameter("yesterday", yesterday)
                    .executeUpdate();

            tx.commit();
            return updated;
        } catch (Exception e) {
            if (tx != null && tx.isActive()) {
                tx.rollback();
            }
            throw new RuntimeException("Ошибка БД при сбросе просроченных серий", e);
        }
    }
}
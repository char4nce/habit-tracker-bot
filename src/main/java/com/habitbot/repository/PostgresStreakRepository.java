package com.habitbot.repository;

import com.habitbot.model.Habit;
import com.habitbot.model.HabitParticipant;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;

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
}
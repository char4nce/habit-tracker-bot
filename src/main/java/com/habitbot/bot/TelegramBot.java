package com.habitbot.bot;

import com.habitbot.repository.PostgresHabitRepository;
import com.habitbot.repository.PostgresStreakRepository;
import com.habitbot.service.BotReply;
import com.habitbot.service.HabitCommandHandler;
import com.habitbot.service.HabitReminder;
import com.habitbot.service.StreakService;
import org.hibernate.SessionFactory;
import org.telegram.telegrambots.longpolling.TelegramBotsLongPollingApplication;
import org.telegram.telegrambots.longpolling.util.DefaultLongPollingUpdateConsumer;
import org.telegram.telegrambots.client.okhttp.OkHttpTelegramClient;
import org.telegram.telegrambots.meta.api.methods.AnswerCallbackQuery;
import org.telegram.telegrambots.meta.api.methods.GetMe;
import org.telegram.telegrambots.meta.api.methods.commands.SetMyCommands;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.methods.updatingmessages.EditMessageText;
import org.telegram.telegrambots.meta.api.objects.CallbackQuery;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.commands.BotCommand;
import org.telegram.telegrambots.meta.api.objects.commands.scope.BotCommandScope;
import org.telegram.telegrambots.meta.api.objects.commands.scope.BotCommandScopeDefault;
import org.telegram.telegrambots.meta.api.objects.commands.scope.BotCommandScopeAllGroupChats;
import org.telegram.telegrambots.meta.api.objects.commands.scope.BotCommandScopeAllPrivateChats;
import org.telegram.telegrambots.meta.api.objects.message.MaybeInaccessibleMessage;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.ReplyKeyboard;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.ReplyKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.ReplyKeyboardRemove;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardButton;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardRow;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.KeyboardRow;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.meta.generics.TelegramClient;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class TelegramBot extends DefaultLongPollingUpdateConsumer implements Bot {

    private static final String BUTTON_TODAY = "📅 Сегодня";
    private static final String BUTTON_LIST = "📋 Все привычки";
    private static final String BUTTON_ADD = "＋ Добавить";
    private static final String BUTTON_CATEGORY = "📁 Категории";

    private static final Map<String, String> BUTTON_COMMANDS = Map.of(
            BUTTON_TODAY, "/today",
            BUTTON_LIST, "/list",
            BUTTON_ADD, "/add",
            BUTTON_CATEGORY, "/category");

    private final String token;
    private final TelegramClient client;
    private final HabitCommandHandler handler;
    private final ReplyKeyboardMarkup bottomMenu = buildBottomMenu();
    private final HabitReminder reminder;
    private String botUsername;

    public TelegramBot(SessionFactory sessionFactory) {
        this.token = System.getenv("BOT_TOKEN");
        if (token == null || token.isBlank()) {
            throw new IllegalStateException(
                    "Не задан токен Telegram-бота: установите переменную BOT_TOKEN");
        }
        this.client = new OkHttpTelegramClient(token);
        PostgresHabitRepository repository = new PostgresHabitRepository(sessionFactory);
        PostgresStreakRepository streakRepository = new PostgresStreakRepository(sessionFactory);
        StreakService streakService = new StreakService(streakRepository);
        this.handler = new HabitCommandHandler(repository, streakService);
        this.reminder = new HabitReminder(streakService);
    }

    @Override
    public void run() {
        try {
            botUsername = client.execute(new GetMe()).getUserName();
            if (botUsername == null || botUsername.isBlank()) {
                throw new IllegalStateException("Не удалось определить имя Telegram-бота");
            }
            new TelegramBotsLongPollingApplication().registerBot(token, this);
            setCommandMenu();
            reminder.start();
            Runtime.getRuntime().addShutdownHook(new Thread(reminder::stop));
            System.out.println("Telegram-бот запущен. Напишите ему в Telegram. Остановить: Ctrl+C.");
        } catch (TelegramApiException e) {
            System.out.println("Не удалось запустить бота: " + e.getMessage());
            Throwable cause = e.getCause();
            while (cause != null) {
                System.out.println("Причина: " + cause);
                cause = cause.getCause();
            }
        }
    }

    private void setCommandMenu() {
        List<BotCommand> personalCommands = List.of(
                command("start", "Начать работу"),
                command("today", "План на сегодня"),
                command("list", "Личные привычки"),
                command("add", "Добавить привычку"),
                command("done", "Отметить выполнение"),
                command("skip", "Пропустить на сегодня"),
                command("category", "Привычки по категориям"),
                command("stats", "Статистика за день"),
                command("delete", "Удалить привычку"),
                command("cancel", "Отменить действие"));
        List<BotCommand> groupCommands = List.of(
                command("start", "Начать работу"),
                command("list", "Совместные привычки"),
                command("new_shared", "Создать совместную привычку"),
                command("join", "Вступить в совместную привычку"),
                command("done_shared", "Отметить выполнение совместной привычки"),
                command("streaks", "Просмотреть серии"));
        setCommands(new BotCommandScopeDefault(), List.of(
                command("start", "Начать работу"),
                command("list", "Список привычек")));
        setCommands(new BotCommandScopeAllPrivateChats(), personalCommands);
        setCommands(new BotCommandScopeAllGroupChats(), groupCommands);
    }

    private void setCommands(BotCommandScope scope, List<BotCommand> commands) {
        try {
            client.execute(SetMyCommands.builder().scope(scope).commands(commands).build());
        } catch (TelegramApiException e) {
            System.out.println("Не удалось задать меню команд: " + e.getMessage());
        }
    }

    private static BotCommand command(String name, String description) {
        return BotCommand.builder().command(name).description(description).build();
    }

    private static ReplyKeyboardMarkup buildBottomMenu() {
        return ReplyKeyboardMarkup.builder()
                .keyboard(List.of(
                        new KeyboardRow(BUTTON_TODAY, BUTTON_LIST),
                        new KeyboardRow(BUTTON_ADD, BUTTON_CATEGORY)))
                .resizeKeyboard(true)  
                .isPersistent(true)    
                .build();
    }

    @Override
    public void consume(Update update) {
        if (update.hasCallbackQuery()) {
            onButtonPressed(update.getCallbackQuery());
            return;
        }
        if (!update.hasMessage() || !update.getMessage().hasText()) {
            return;
        }
        var incoming = update.getMessage();
        boolean groupChat = incoming.getChat().isGroupChat() || incoming.getChat().isSuperGroupChat();
        if (!groupChat && !incoming.getChat().isUserChat()) {
            return;
        }

        long chatId = incoming.getChatId();
        String text = incoming.getText().stripLeading();
        if (text.startsWith("/") && isCommandForAnotherBot(text, botUsername)) {
            return;
        }

        String command = BUTTON_COMMANDS.get(text);
        if (command != null) {
            text = command;
        }

        var sender = incoming.getSenderChat() == null ? incoming.getFrom() : null;
        Long userId = null;
        String displayName = null;
        if (sender != null) {
            userId = sender.getId();
            String username = sender.getUserName();
            displayName = username == null || username.isBlank()
                    ? sender.getFirstName()
                    : "@" + username;
        }
        BotReply reply = handler.handle(chatId, userId, displayName, text, groupChat);
        if (reply == null) {
            return;
        }

        ReplyKeyboard keyboard;
        if (groupChat) {
            keyboard = ReplyKeyboardRemove.builder().removeKeyboard(true).build();
        } else {
            keyboard = reply.buttons().isEmpty() ? bottomMenu : inlineKeyboard(reply);
        }
        sendReply(chatId, reply.text(), keyboard);
    }

    static boolean isCommandForAnotherBot(String text, String botUsername) {
        String command = text.split("\\s+", 2)[0];
        int at = command.indexOf('@');
        return at >= 0 && !command.substring(at + 1).equalsIgnoreCase(botUsername);
    }

    private void sendReply(long chatId, String text, ReplyKeyboard keyboard) {
        try {
            List<String> parts = splitReply(text);
            for (int i = 0; i < parts.size(); i++) {
                SendMessage message = SendMessage.builder()
                        .chatId(chatId)
                        .text(parts.get(i))
                        .replyMarkup(i == parts.size() - 1 ? keyboard : null)
                        .build();
                client.execute(message);
            }
        } catch (TelegramApiException e) {
            System.out.println("Не удалось отправить сообщение: " + e.getMessage());
        }
    }

    static List<String> splitReply(String text) {
        List<String> parts = new ArrayList<>();
        while (text.length() > 4000) {
            int end = text.lastIndexOf('\n', 3999) + 1;
            if (end <= 1) {
                end = 4000;
                if (Character.isHighSurrogate(text.charAt(end - 1))) {
                    end--;
                }
            }
            parts.add(text.substring(0, end));
            text = text.substring(end);
        }
        if (!text.isEmpty()) {
            parts.add(text);
        }
        return parts;
    }

    private void onButtonPressed(CallbackQuery query) {
        MaybeInaccessibleMessage pressed = query.getMessage();
        boolean personalChat = pressed != null && pressed.getChat().isUserChat();
        try {
            var answer = AnswerCallbackQuery.builder().callbackQueryId(query.getId());
            if (!personalChat) {
                answer.text("Личные привычки доступны только в личном чате с ботом.");
            }
            client.execute(answer.build());
        } catch (TelegramApiException e) {
            System.out.println("Не удалось ответить на нажатие кнопки: " + e.getMessage());
        }

        if (!personalChat || query.getData() == null) {
            return;
        }
        long chatId = pressed.getChatId();

        BotReply reply = handler.handleButton(chatId, query.getData());
        if (reply == null) {
            return;   // нажатие нужно проигнорировать (например, повторное)
        }

        EditMessageText edit = EditMessageText.builder()
                .chatId(chatId)
                .messageId(pressed.getMessageId())
                .text(reply.text())
                .replyMarkup(reply.buttons().isEmpty() ? null : inlineKeyboard(reply))
                .build();
        try {
            client.execute(edit);
        } catch (TelegramApiException e) {
            System.out.println("Не удалось изменить сообщение: " + e.getMessage());
        }
    }

    private static InlineKeyboardMarkup inlineKeyboard(BotReply reply) {
        List<InlineKeyboardRow> rows = new ArrayList<>();
        for (List<BotReply.Button> line : reply.buttons()) {
            InlineKeyboardRow row = new InlineKeyboardRow();
            for (BotReply.Button button : line) {
                row.add(InlineKeyboardButton.builder()
                        .text(button.label())
                        .callbackData(button.data())
                        .build());
            }
            rows.add(row);
        }
        return InlineKeyboardMarkup.builder().keyboard(rows).build();
    }
}

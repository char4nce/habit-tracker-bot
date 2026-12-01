package com.habitbot.service;

import java.util.List;

public record BotReply(String text, List<List<Button>> buttons) {

    public record Button(String label, String data) {
    }

    public static BotReply of(String text) {
        return new BotReply(text, List.of());
    }
}

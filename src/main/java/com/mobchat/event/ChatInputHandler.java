package com.mobchat.event;

import com.mobchat.MobChatMod;
import com.mobchat.ai.ClaudeClient;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.minecraft.network.message.SignedMessage;
import net.minecraft.server.filter.FilteredMessage;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

import java.util.UUID;

public class ChatInputHandler {

    public static void register() {
        // Перехватываем сообщения в чате
        ServerMessageEvents.ALLOW_CHAT_MESSAGE.register(ChatInputHandler::onChatMessage);
    }

    private static boolean onChatMessage(SignedMessage message, ServerPlayerEntity player, net.minecraft.network.message.MessageType.Parameters params) {
        UUID playerUUID = player.getUuid();

        // Проверяем: есть ли активная сессия с мобом?
        if (!MobChatMod.activeChatSessions.containsKey(playerUUID)) {
            return true; // Нет сессии — пропускаем сообщение обычно
        }

        String text = message.getSignedContent().trim();

        // Команда выхода из диалога
        if (text.equalsIgnoreCase("стоп") || text.equalsIgnoreCase("stop") || text.equalsIgnoreCase("пока")) {
            UUID mobUUID = MobChatMod.activeChatSessions.get(playerUUID);
            String mobName = MobChatMod.mobNames.getOrDefault(mobUUID, "моб");

            MobChatMod.activeChatSessions.remove(playerUUID);
            ClaudeClient.clearHistory(playerUUID);

            player.sendMessage(Text.literal("§e[MobChat] §7Вы закончили разговор с §f" + mobName + "§7."), false);
            return false; // Не показываем "стоп" всем в чате
        }

        // Получаем имя моба
        UUID mobUUID = MobChatMod.activeChatSessions.get(playerUUID);
        String mobName = MobChatMod.mobNames.getOrDefault(mobUUID, "неизвестный моб");

        // Показываем сообщение игрока только ему самому (не всему серверу)
        player.sendMessage(Text.literal("§7[Вы -> " + mobName + "] §f" + text), false);

        // Отправляем к Claude
        ClaudeClient.askMob(player, mobName, text);

        // Возвращаем false — сообщение не уходит в общий чат
        return false;
    }
}

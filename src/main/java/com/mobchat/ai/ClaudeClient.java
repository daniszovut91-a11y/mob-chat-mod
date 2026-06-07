package com.mobchat.ai;

import com.google.gson.*;
import com.mobchat.MobChatMod;
import com.mobchat.config.ModConfig;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;

import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;

public class ClaudeClient {

    private static final String API_URL = "https://api.anthropic.com/v1/messages";
    private static final HttpClient HTTP_CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    // История диалога: UUID игрока -> список сообщений
    private static final Map<UUID, List<Map<String, String>>> conversationHistory = new ConcurrentHashMap<>();

    private static final ExecutorService EXECUTOR = Executors.newCachedThreadPool();

    /**
     * Отправляет сообщение игрока мобу и получает ответ от Claude.
     */
    public static void askMob(ServerPlayerEntity player, String mobType, String playerMessage) {
        String apiKey = ModConfig.getApiKey();
        if (apiKey == null || apiKey.isBlank() || apiKey.equals("YOUR_API_KEY_HERE")) {
            player.sendMessage(Text.literal("§c[MobChat] API ключ не настроен! Отредактируй config/mobchat.json"), false);
            return;
        }

        UUID playerUUID = player.getUuid();

        // Инициализируем историю если нет
        conversationHistory.putIfAbsent(playerUUID, new ArrayList<>());
        List<Map<String, String>> history = conversationHistory.get(playerUUID);

        // Добавляем сообщение игрока
        Map<String, String> userMsg = new HashMap<>();
        userMsg.put("role", "user");
        userMsg.put("content", playerMessage);
        history.add(userMsg);

        // Системный промпт для моба
        String systemPrompt = buildSystemPrompt(mobType);

        // Запускаем запрос асинхронно чтобы не блокировать сервер
        EXECUTOR.submit(() -> {
            try {
                String response = sendRequest(apiKey, systemPrompt, history);

                // Добавляем ответ в историю
                Map<String, String> assistantMsg = new HashMap<>();
                assistantMsg.put("role", "assistant");
                assistantMsg.put("content", response);
                history.add(assistantMsg);

                // Ограничиваем историю (последние 20 сообщений)
                if (history.size() > 20) {
                    history.subList(0, history.size() - 20).clear();
                }

                // Отправляем ответ игроку в основном потоке
                player.getServer().execute(() -> {
                    player.sendMessage(Text.literal("§b[" + mobType + "] §f" + response), false);
                });

            } catch (Exception e) {
                MobChatMod.LOGGER.error("Ошибка Claude API: ", e);
                player.getServer().execute(() -> {
                    player.sendMessage(Text.literal("§c[MobChat] Ошибка соединения с Claude API: " + e.getMessage()), false);
                });
            }
        });
    }

    /**
     * Очищает историю диалога игрока.
     */
    public static void clearHistory(UUID playerUUID) {
        conversationHistory.remove(playerUUID);
    }

    private static String buildSystemPrompt(String mobType) {
        return switch (mobType) {
            case "Корова"    -> "Ты корова в мире Minecraft. Ты мирное, добродушное животное. Любишь траву и мычать. Отвечай коротко (1-2 предложения), иногда вставляй 'Муу!' в речь. Говори по-русски.";
            case "Свинья"    -> "Ты свинья в мире Minecraft. Ты любопытная и немного глуповатая. Обожаешь морковку. Иногда хрюкай. Отвечай коротко, говори по-русски.";
            case "Овца"      -> "Ты овца в мире Minecraft. Ты спокойная и немного рассеянная. Очень переживаешь когда тебя стригут. Говори по-русски, коротко.";
            case "Курица"    -> "Ты курица в мире Minecraft. Ты нервная и суетливая. Гордишься своими яйцами. Иногда говори 'Кок-кок!'. Говори по-русски, коротко.";
            case "Волк"      -> "Ты волк в мире Minecraft. Если приручён — верный и преданный. Если дикий — осторожный и независимый. Говори по-русски, коротко.";
            case "Кот"       -> "Ты кот в мире Minecraft. Ты высокомерный и независимый. Делаешь вид что тебе всё равно, но иногда проявляешь ласку. Говори по-русски, коротко.";
            case "Крипер"    -> "Ты крипер в Minecraft. Ты очень хочешь подружиться с игроком, но знаешь что взорвёшься если подойдёшь близко. Это тебя расстраивает. Говори по-русски, немного грустно, коротко. Никогда не угрожай взрывом.";
            case "Зомби"     -> "Ты зомби в Minecraft. Твой мозг почти не работает. Говоришь обрывками фраз, думаешь только о мозгах. Изредка проявляй проблески разума. Говори по-русски.";
            case "Скелет"    -> "Ты скелет в Minecraft. Ты философски относишься к своему положению. Любишь мрачный юмор о костях и смерти. Говори по-русски, коротко.";
            case "Паук"      -> "Ты паук в Minecraft. Ты пугаешь людей но обижаешься когда тебя боятся. Любишь темноту. Говори по-русски, немного зловеще, коротко.";
            case "Эндермен"  -> "Ты Эндермен в Minecraft. Ты очень не любишь когда на тебя смотрят. Говоришь загадочно и обрывисто. Иногда телепортируешься в середине мысли. Говори по-русски.";
            default          -> "Ты " + mobType + " в мире Minecraft. Оставайся в роли этого существа. Отвечай коротко (1-2 предложения). Говори по-русски.";
        };
    }

    private static String sendRequest(String apiKey, String systemPrompt, List<Map<String, String>> history) throws Exception {
        Gson gson = new Gson();

        // Строим тело запроса
        Map<String, Object> requestBody = new LinkedHashMap<>();
        requestBody.put("model", "claude-sonnet-4-20250514");
        requestBody.put("max_tokens", 200);
        requestBody.put("system", systemPrompt);
        requestBody.put("messages", history);

        String jsonBody = gson.toJson(requestBody);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(API_URL))
                .header("Content-Type", "application/json")
                .header("x-api-key", apiKey)
                .header("anthropic-version", "2023-06-01")
                .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
                .timeout(Duration.ofSeconds(30))
                .build();

        HttpResponse<String> response = HTTP_CLIENT.send(request, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() != 200) {
            throw new RuntimeException("API вернул ошибку " + response.statusCode() + ": " + response.body());
        }

        // Парсим ответ
        JsonObject json = JsonParser.parseString(response.body()).getAsJsonObject();
        JsonArray content = json.getAsJsonArray("content");
        if (content == null || content.isEmpty()) {
            throw new RuntimeException("Пустой ответ от API");
        }

        return content.get(0).getAsJsonObject().get("text").getAsString();
    }
}

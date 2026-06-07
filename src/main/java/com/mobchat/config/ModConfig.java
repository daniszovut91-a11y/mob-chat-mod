package com.mobchat.config;

import com.google.gson.*;
import com.mobchat.MobChatMod;
import net.fabricmc.loader.api.FabricLoader;

import java.io.*;
import java.nio.file.*;

public class ModConfig {

    private static final Path CONFIG_PATH = FabricLoader.getInstance()
            .getConfigDir()
            .resolve("mobchat.json");

    private static String apiKey = "YOUR_API_KEY_HERE";

    public static void load() {
        if (!Files.exists(CONFIG_PATH)) {
            save(); // Создаём дефолтный конфиг
            MobChatMod.LOGGER.info("[MobChat] Создан конфиг: config/mobchat.json — вставь свой API ключ!");
            return;
        }

        try (Reader reader = new FileReader(CONFIG_PATH.toFile())) {
            JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
            if (json.has("api_key")) {
                apiKey = json.get("api_key").getAsString();
            }
            MobChatMod.LOGGER.info("[MobChat] Конфиг загружен успешно.");
        } catch (Exception e) {
            MobChatMod.LOGGER.error("[MobChat] Ошибка чтения конфига: ", e);
        }
    }

    public static void save() {
        JsonObject json = new JsonObject();
        json.addProperty("api_key", apiKey);
        json.addProperty("_comment", "Вставь сюда свой Anthropic API ключ: https://console.anthropic.com/");

        try (Writer writer = new FileWriter(CONFIG_PATH.toFile())) {
            new GsonBuilder().setPrettyPrinting().create().toJson(json, writer);
        } catch (Exception e) {
            MobChatMod.LOGGER.error("[MobChat] Ошибка сохранения конфига: ", e);
        }
    }

    public static String getApiKey() {
        return apiKey;
    }
}

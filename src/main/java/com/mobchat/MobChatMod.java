package com.mobchat;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.entity.passive.*;
import net.minecraft.entity.mob.*;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.world.World;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.mobchat.ai.ClaudeClient;
import com.mobchat.config.ModConfig;
import com.mobchat.event.ChatInputHandler;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class MobChatMod implements ModInitializer {

    public static final String MOD_ID = "mobchat";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    // Хранит UUID игрока -> UUID моба, с которым он разговаривает
    public static final Map<UUID, UUID> activeChatSessions = new HashMap<>();
    // Храним имена мобов для контекста
    public static final Map<UUID, String> mobNames = new HashMap<>();

    @Override
    public void onInitialize() {
        LOGGER.info("MobChat Mod загружен! Теперь мобы умеют разговаривать.");

        // Загружаем конфиг (API ключ)
        ModConfig.load();

        // Регистрируем обработчик чата
        ChatInputHandler.register();

        // Игрок нажимает ПКМ по мобу - начинается диалог
        UseEntityCallback.EVENT.register(this::onPlayerUseMob);
    }

    private ActionResult onPlayerUseMob(PlayerEntity player, World world, Hand hand, Entity entity, net.minecraft.util.hit.EntityHitResult hitResult) {
        // Только на сервере
        if (world.isClient()) return ActionResult.PASS;
        if (!(player instanceof ServerPlayerEntity serverPlayer)) return ActionResult.PASS;

        // Проверяем что это живое существо (моб или животное)
        if (!(entity instanceof MobEntity)) return ActionResult.PASS;

        // Игнорируем мобов, у которых есть GUI (например, лошади, торговцы)
        if (entity instanceof VillagerEntity || entity instanceof WanderingTraderEntity) {
            return ActionResult.PASS;
        }

        UUID playerUUID = player.getUuid();
        UUID mobUUID = entity.getUuid();
        String mobType = getMobPersonality(entity);

        // Начинаем сессию
        activeChatSessions.put(playerUUID, mobUUID);
        mobNames.put(mobUUID, mobType);

        player.sendMessage(Text.literal(
            "§e[MobChat] §aВы начали разговор с §f" + mobType + "§a! Напишите в чат. Введите §c'стоп'§a чтобы закончить."
        ), false);

        // Первое приветствие от моба через Claude
        ClaudeClient.askMob(serverPlayer, mobType, "Игрок только что подошёл к тебе и хочет поговорить. Поприветствуй его коротко, оставаясь в роли.");

        return ActionResult.SUCCESS;
    }

    public static String getMobPersonality(Entity entity) {
        return switch (entity.getType().getTranslationKey()) {
            case "entity.minecraft.cow"         -> "Корова";
            case "entity.minecraft.pig"         -> "Свинья";
            case "entity.minecraft.sheep"       -> "Овца";
            case "entity.minecraft.chicken"     -> "Курица";
            case "entity.minecraft.wolf"        -> "Волк";
            case "entity.minecraft.cat"         -> "Кот";
            case "entity.minecraft.creeper"     -> "Крипер";
            case "entity.minecraft.zombie"      -> "Зомби";
            case "entity.minecraft.skeleton"    -> "Скелет";
            case "entity.minecraft.spider"      -> "Паук";
            case "entity.minecraft.enderman"    -> "Эндермен";
            case "entity.minecraft.villager"    -> "Житель";
            case "entity.minecraft.witch"       -> "Ведьма";
            case "entity.minecraft.blaze"       -> "Ифрит";
            case "entity.minecraft.ghast"       -> "Гаст";
            default -> entity.getType().getTranslationKey()
                            .replace("entity.minecraft.", "")
                            .replace("_", " ");
        };
    }
}

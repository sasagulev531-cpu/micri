package Frontiks.Craft.gui;

import Frontiks.Craft.mining.MiningSettings;
import Frontiks.Craft.utils.color;
import Frontiks.Craft.work.WorkManager;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;

import java.util.Arrays;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class WorkMenu {

    private static final String TITLE = "               &#777070&lШ&#716A6A&lа&#6B6564&lх&#645F5F&lт&#5E5A59&lе&#585453&lр";
    private static final int SIZE = 27;
    public static final String MENU_ID = "work_menu";

    private static final String WORK_SKULL_TEXTURE = "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvNGY5OWRjMzJhZDRlZGFkNTI5ODVlZmQ3ZTNhZWI0MmI0MzY1NDA3MTM3MzY3NDJmNmQ5YTNiOTFjMzVlZjg3MSJ9fX0=";
    private static final Map<UUID, Boolean> OPENED_FROM_HUB = new ConcurrentHashMap<>();
    private static volatile MiningSettings defaultSettings;

    public static void setDefaultSettings(MiningSettings settings) {
        defaultSettings = settings;
    }

    /** Показывать ли кнопку «Задачи шахтёра» в меню работы (Задача 3.2). */
    public static boolean shouldShowQuestButton(MiningSettings settings) {
        return settings != null
                && settings.questsEnabled()
                && !settings.questsConfigV2().quests().isEmpty();
    }

    public static void openFromHub(Player p, MiningSettings settings) {
        OPENED_FROM_HUB.put(p.getUniqueId(), Boolean.TRUE);
        open(p, settings);
    }

    public static void openFromHub(Player p) {
        openFromHub(p, defaultSettings);
    }

    public static void openDirect(Player p, MiningSettings settings) {
        OPENED_FROM_HUB.put(p.getUniqueId(), Boolean.FALSE);
        open(p, settings);
    }

    public static void openDirect(Player p) {
        openDirect(p, defaultSettings);
    }

    public static boolean isOpenedFromHub(UUID playerId) {
        return Boolean.TRUE.equals(OPENED_FROM_HUB.get(playerId));
    }

    public static void open(Player p) {
        open(p, defaultSettings);
    }

    public static void open(Player p, MiningSettings settings) {
        MiningSettings eff = settings != null ? settings : defaultSettings;
        Inventory inv = Bukkit.createInventory(null, SIZE, color.color(TITLE));

        // Фоновое стекло
        ItemStack glass = createGlass();
        for (int i = 0; i < SIZE; i++) {
            inv.setItem(i, glass);
        }

        // Кнопка "Задачи шахтёра" (слот 12) — показывается ТОЛЬКО если квесты включены и не пусты
        if (shouldShowQuestButton(eff)) {
            inv.setItem(12, createQuestButton());
        }

        // Кнопка "Начать/Закончить работу" (слот 14)
        inv.setItem(14, createWorkButton(p));

        // Информация (слот 4)
        inv.setItem(4, createInfo(p));

        if (isOpenedFromHub(p.getUniqueId())) {
            ItemStack back = new ItemStack(Material.SPECTRAL_ARROW);
            ItemMeta bm = back.getItemMeta();
            if (bm != null) {
                bm.setDisplayName(color.color("&e← К выбору работ"));
                bm.setLore(Arrays.asList(color.color("&7Вернуться к списку профессий")));
                back.setItemMeta(bm);
            }
            inv.setItem(22, back);
        }

        p.openInventory(inv);
        // Запоминаем после openInventory, чтобы закрытие предыдущего GUI не стирало MENU_ID
        MenuManager.setMenu(p.getUniqueId(), MENU_ID);
    }

    private static ItemStack createGlass() {
        ItemStack glass = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta meta = glass.getItemMeta();
        meta.setDisplayName(" ");
        glass.setItemMeta(meta);
        return glass;
    }

    private static ItemStack createSkull(String texture, String displayName, java.util.List<String> lore) {
        ItemStack skull = new ItemStack(Material.PLAYER_HEAD);
        SkullMeta meta = (SkullMeta) skull.getItemMeta();

        if (meta != null) {
            try {
                com.destroystokyo.paper.profile.PlayerProfile profile =
                        Bukkit.createProfile(UUID.randomUUID());
                profile.setProperty(new com.destroystokyo.paper.profile.ProfileProperty("textures", texture));
                meta.setPlayerProfile(profile);
            } catch (Throwable ignored) {
            }

            meta.setDisplayName(color.color(displayName));
            if (lore != null && !lore.isEmpty()) {
                meta.setLore(lore.stream().map(color::color).toList());
            }
            skull.setItemMeta(meta);
        }

        return skull;
    }

    private static ItemStack createWorkButton(Player p) {
        boolean isWorking = WorkManager.isWorking(p);

        String displayName = isWorking ? "&c&lЗАКОНЧИТЬ РАБОТУ" : "&a&lНАЧАТЬ РАБОТУ";
        java.util.List<String> lore;

        if (isWorking) {
            lore = Arrays.asList(
                    "&7Нажмите, чтобы закончить работу",
                    "&7Вы заработали: &f" + WorkManager.getEarned(p) + " &7монет"
            );
        } else {
            lore = Arrays.asList(
                    "&7Нажмите, чтобы начать работу"
            );
        }

        return createSkull(WORK_SKULL_TEXTURE, displayName, lore);
    }

    private static ItemStack createQuestButton() {
        ItemStack item = new ItemStack(Material.WRITABLE_BOOK);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(color.color("&6&lЗадачи шахтёра"));
            meta.setLore(Arrays.asList(
                    color.color("&7Ежедневные и недельные задачи"),
                    color.color("&7с наградой в монетах"),
                    color.color(""),
                    color.color("&eНажмите, чтобы открыть")
            ));
            item.setItemMeta(meta);
        }
        return item;
    }

    private static ItemStack createInfo(Player p) {
        boolean isWorking = WorkManager.isWorking(p);
        int earned = WorkManager.getEarned(p);

        ItemStack paper = new ItemStack(Material.PAPER);
        ItemMeta meta = paper.getItemMeta();

        meta.setDisplayName(color.color("&6&lИнформация"));
        meta.setLore(Arrays.asList(
                color.color("&7Статус: " + (isWorking ? "&aРаботает" : "&cНе работает")),
                color.color("&7Заработано: &f" + earned + " &7монет")
        ));

        paper.setItemMeta(meta);
        return paper;
    }
}

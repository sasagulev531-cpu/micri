package Frontiks.Craft.listeners;

import Frontiks.Craft.gui.MenuManager;
import Frontiks.Craft.gui.WorkHubMenu;
import Frontiks.Craft.gui.WorkMenu;
import Frontiks.Craft.mining.MiningSettings;
import Frontiks.Craft.quests.QuestManager;
import Frontiks.Craft.quests.QuestsMenu;
import Frontiks.Craft.utils.color;
import Frontiks.Craft.work.WorkManager;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;

public class WorkMenuListener implements Listener {

    private final QuestManager questManager;
    private final MiningSettings settings;

    public WorkMenuListener(QuestManager questManager, MiningSettings settings) {
        this.questManager = questManager;
        this.settings = settings;
    }

    public WorkMenuListener() {
        this(null, null);
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player p)) return;

        if (e.getView() == null || e.getView().getTitle() == null) return;

        // 1) Клики в хабе выбора работ (/work)
        if (MenuManager.isInMenu(p.getUniqueId(), WorkHubMenu.MENU_ID)) {
            e.setCancelled(true);
            int slot = e.getRawSlot();
            if (slot < 0 || slot >= WorkHubMenu.INV_SIZE) return;
            if (slot == 22) {
                p.closeInventory();
                return;
            }
            String jobId = WorkHubMenu.jobIdAt(p.getUniqueId(), slot);
            if (jobId != null) {
                MenuManager.removeMenu(p.getUniqueId());
                WorkHubMenu.clearState(p.getUniqueId());
                WorkMenu.openFromHub(p, settings);
            }
            return;
        }

        // 2) Клики в меню конкретной работы (Шахтёр)
        if (!MenuManager.isInMenu(p.getUniqueId(), WorkMenu.MENU_ID)) {
            return;
        }

        e.setCancelled(true);

        // Игнорируем клики по собственному нижнему инвентарю игрока
        if (e.getRawSlot() < 0 || e.getRawSlot() >= 27) {
            return;
        }

        int slot = e.getRawSlot();

        if (slot == 22 && WorkMenu.isOpenedFromHub(p.getUniqueId())) {
            MenuManager.removeMenu(p.getUniqueId());
            WorkHubMenu.open(p, settings);
            return;
        }

        // Слот 12 - Задачи шахтёра (доступен ТОЛЬКО если квесты включены и не пусты)
        if (slot == 12) {
            if (!WorkMenu.shouldShowQuestButton(settings)) {
                return;
            }
            MenuManager.removeMenu(p.getUniqueId());
            if (!p.hasPermission("fcp.jobs.quests")) {
                p.closeInventory();
                p.sendMessage(color.color("" + Frontiks.Craft.utils.Msg.PREFIX + "&cНет прав."));
                return;
            }
            if (questManager != null && settings != null) {
                new QuestsMenu(questManager, settings).openFromWork(p);
            } else {
                p.closeInventory();
                Bukkit.dispatchCommand(p, "fcp-jobs:quests");
            }
            return;
        }

        // Слот 14 - Начать/Закончить работу
        if (slot == 14) {
            if (WorkManager.isWorking(p)) {
                WorkManager.stop(p);
            } else {
                if (!Frontiks.Craft.work.HrabotaConfig.contains(p.getLocation())) {
                    p.closeInventory();
                    p.sendMessage(color.color("" + Frontiks.Craft.utils.Msg.PREFIX + "&cВы должны находиться в зоне шахты, чтобы начать работу!"));
                    return;
                }
                WorkManager.start(p);
            }

            p.closeInventory();
            WorkMenu.open(p, settings);
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (!(e.getWhoClicked() instanceof Player p)) return;

        if (MenuManager.isInMenu(p.getUniqueId(), WorkMenu.MENU_ID)
                || MenuManager.isInMenu(p.getUniqueId(), WorkHubMenu.MENU_ID)) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent e) {
        if (!(e.getPlayer() instanceof Player p)) return;

        if (MenuManager.isInMenu(p.getUniqueId(), WorkMenu.MENU_ID)) {
            MenuManager.removeMenu(p.getUniqueId());
        } else if (MenuManager.isInMenu(p.getUniqueId(), WorkHubMenu.MENU_ID)) {
            MenuManager.removeMenu(p.getUniqueId());
            WorkHubMenu.clearState(p.getUniqueId());
        }
    }
}

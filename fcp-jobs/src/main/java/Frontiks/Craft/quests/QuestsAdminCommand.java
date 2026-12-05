package Frontiks.Craft.quests;

import Frontiks.Craft.api.FcpPermissions;
import Frontiks.Craft.mining.MiningSettings;
import Frontiks.Craft.quests.v2.QuestV2Models;
import Frontiks.Craft.utils.Msg;
import Frontiks.Craft.utils.color;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * Админ-команда управления и диагностики quests.yml (/questsadmin | /qadmin status|off|validate|reload).
 * Право: fcp.admin.jobs.quests (или консоль сервера).
 */
public final class QuestsAdminCommand implements CommandExecutor, TabCompleter {

    private static final List<String> SUBS = List.of("status", "on", "off", "validate", "reload");

    private final QuestManager quests;
    private final MiningSettings settings;

    public QuestsAdminCommand(QuestManager quests, MiningSettings settings) {
        this.quests = quests;
        this.settings = settings;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (sender instanceof Player p && !FcpPermissions.adminOr(p, "fcp.admin.jobs.quests")) {
            p.sendMessage(color.color(Msg.PREFIX + "&cНет прав (fcp.admin.jobs.quests)."));
            return true;
        }

        String sub = args.length == 0 ? "status" : args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "on" -> {
                boolean saved = settings.forceEnableQuestsOnDisk();
                quests.syncPoolsAndTopUp();
                if (saved) {
                    sender.sendMessage(color.color(Msg.PREFIX
                            + "&aКвесты ВКЛЮЧЕНЫ (&fenabled: true &aв quests.yml). Загружено заданий: &f"
                            + settings.questsConfigV2().quests().size() + "&a."));
                } else {
                    sender.sendMessage(color.color(Msg.PREFIX
                            + "&cНе удалось обновить quests.yml на диске — проверьте консоль сервера."));
                }
            }
            case "off" -> {
                boolean saved = settings.forceDisableQuestsOnDisk();
                int cleaned = quests.clearAllBucketsAndFlush();
                if (saved) {
                    sender.sendMessage(color.color(Msg.PREFIX
                            + "&aКвесты полностью ВЫКЛЮЧЕНЫ (&fenabled: false &aв quests.yml). "
                            + "Очищено профилей с корзинами: &f" + cleaned + "&a."));
                } else {
                    sender.sendMessage(color.color(Msg.PREFIX
                            + "&cНе удалось обновить quests.yml на диске — проверьте консоль сервера."));
                }
            }
            case "status" -> sendStatus(sender);
            case "reload" -> {
                settings.reload();
                quests.syncPoolsAndTopUp();
                sender.sendMessage(color.color(Msg.PREFIX + "&aКонфиг quests.yml перезагружен."));
                sendStatus(sender);
            }
            case "validate" -> {
                sender.sendMessage(color.color(Msg.PREFIX + "&6Отчёт валидации quests.yml:"));
                for (String line : quests.validateReport()) {
                    sender.sendMessage(color.color("  " + line));
                }
            }
            default -> sender.sendMessage(color.color(Msg.PREFIX + "&eИспользование: /" + label + " <status|on|off|validate|reload>"));
        }
        return true;
    }

    private void sendStatus(CommandSender sender) {
        QuestV2Models.QuestsConfig qcfg = settings.questsConfigV2();
        List<String> errs = settings.configErrors();
        sender.sendMessage(color.color("&8---- &6Статус квестов FCP-Jobs &8----"));
        sender.sendMessage(color.color("&7Источник: &f" + settings.questsSource()));
        sender.sendMessage(color.color("&7Включены (enabled): " + (qcfg.enabled() ? "&atrue" : "&cfalse")));
        sender.sendMessage(color.color("&7Загружено заданий: &f" + qcfg.quests().size()));
        sender.sendMessage(color.color("&7Периодов: &f" + qcfg.periods().size()
                + " &8(" + String.join(", ", qcfg.periods().keySet()) + ")"));
        if (errs.isEmpty()) {
            sender.sendMessage(color.color("&7Ошибки/предупреждения: &aнет"));
        } else {
            int show = Math.min(5, errs.size());
            sender.sendMessage(color.color("&cОшибки/предупреждения (показано " + show + " из " + errs.size() + "):"));
            for (int i = 0; i < show; i++) {
                sender.sendMessage(color.color("  &c• &f" + errs.get(i)));
            }
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (sender instanceof Player p && !FcpPermissions.adminOr(p, "fcp.admin.jobs.quests")) {
            return List.of();
        }
        if (args.length == 1) {
            String pref = args[0].toLowerCase(Locale.ROOT);
            return SUBS.stream().filter(s -> s.startsWith(pref)).collect(Collectors.toList());
        }
        return List.of();
    }
}

package Frontiks.Craft.mining;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

/**
 * Чистая логика броска и нормализации лута узла шахты.
 * Правила:
 * 1) Из 1 камня выпадает РОВНО 1 вид ресурса (взвешенный выбор по полю chance).
 * 2) Рудные блоки (*_ORE, RAW_*_BLOCK) автоматически нормализуются в нормальные предметы 1.21.11
 *    (COAL, RAW_IRON, RAW_COPPER, RAW_GOLD, LAPIS_LAZULI, REDSTONE, DIAMOND, EMERALD и т.д.).
 */
public final class LootTable {
    private LootTable() {}

    public record NormalizeResult(
            List<LootEntry> entries,
            int convertedOres,
            int mergedDuplicates,
            boolean reordered
    ) {
        public boolean changed() {
            return convertedOres > 0 || mergedDuplicates > 0 || reordered;
        }
    }

    public static Map<String, Integer> roll(List<LootEntry> loot, Random rng) {
        Map<String, Integer> out = new LinkedHashMap<>();
        if (loot == null || loot.isEmpty()) return out;
        Random random = rng != null ? rng : new Random();

        List<LootEntry> valid = new ArrayList<>();
        double totalWeight = 0.0;
        for (LootEntry e : loot) {
            if (e == null || e.material == null || e.material.isBlank()) continue;
            if (e.chance <= 0.0 || Double.isNaN(e.chance) || Double.isInfinite(e.chance)) continue;
            valid.add(e);
            totalWeight += e.chance;
        }
        if (valid.isEmpty() || totalWeight <= 0.0) return out;

        double r = random.nextDouble() * totalWeight;
        LootEntry chosen = valid.get(valid.size() - 1);
        for (LootEntry e : valid) {
            r -= e.chance;
            if (r < 0.0) {
                chosen = e;
                break;
            }
        }

        // Если в старом конфиге кто-то записал несколько материалов через запятую/пробел — берём только первый токен
        String rawMat = chosen.material.trim();
        int sep = findMultiTokenSeparator(rawMat);
        if (sep > 0) {
            rawMat = rawMat.substring(0, sep).trim();
        }
        String normalizedMat = normalizeDropMaterial(rawMat);
        if (normalizedMat.isEmpty()) return out;

        int min = Math.max(1, chosen.min);
        int max = Math.max(min, chosen.max);
        int count = min == max ? min : min + random.nextInt(max - min + 1);
        if (count > 0) {
            out.put(normalizedMat, count);
        }

        // Жёсткая гарантия: не более 1 ключа в результате при любых входных данных
        if (out.size() > 1) {
            Map.Entry<String, Integer> first = out.entrySet().iterator().next();
            Map<String, Integer> single = new LinkedHashMap<>();
            single.put(first.getKey(), first.getValue());
            return single;
        }
        return out;
    }

    private static int findMultiTokenSeparator(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == ',' || c == ';' || Character.isWhitespace(c)) return i;
        }
        return -1;
    }

    /**
     * Нормализует список лута узла:
     * - превращает *_ORE / RAW_*_BLOCK в нормальные предметы через normalizeDropMaterial;
     * - объединяет дубли материалов (суммируя их шанс с ограничением <= 1.0);
     * - сортирует строки по убыванию шанса.
     */
    public static NormalizeResult normalizeLootList(List<LootEntry> raw) {
        if (raw == null || raw.isEmpty()) {
            return new NormalizeResult(List.of(), 0, 0, false);
        }
        int converted = 0;
        int merged = 0;
        Map<String, LootEntry> byMat = new LinkedHashMap<>();
        List<String> orderBeforeSort = new ArrayList<>();

        for (LootEntry e : raw) {
            if (e == null || e.material == null || e.material.isBlank()) continue;
            String origUpper = e.material.trim().toUpperCase(Locale.ROOT);
            String norm = normalizeDropMaterial(origUpper);
            if (!norm.equals(origUpper)) {
                converted++;
            }
            int min = Math.max(1, e.min);
            int max = Math.max(min, e.max);
            double chance = (Double.isNaN(e.chance) || e.chance <= 0.0) ? 0.01 : Math.min(1.0, e.chance);

            LootEntry existing = byMat.get(norm);
            if (existing == null) {
                byMat.put(norm, new LootEntry(norm, min, max, round4(chance)));
                orderBeforeSort.add(norm);
            } else {
                merged++;
                int mergedMin = Math.min(existing.min, min);
                int mergedMax = Math.max(existing.max, max);
                double mergedChance = Math.min(1.0, round4(existing.chance + chance));
                byMat.put(norm, new LootEntry(norm, mergedMin, mergedMax, mergedChance));
            }
        }

        List<LootEntry> sorted = new ArrayList<>(byMat.values());
        sorted.sort(Comparator.comparingDouble((LootEntry a) -> a.chance).reversed());

        boolean reordered = false;
        for (int i = 0; i < sorted.size(); i++) {
            if (!sorted.get(i).material.equals(orderBeforeSort.get(i))) {
                reordered = true;
                break;
            }
        }
        return new NormalizeResult(sorted, converted, merged, reordered);
    }

    public static double round4(double v) {
        return Math.round(v * 10_000.0) / 10_000.0;
    }

    /**
     * Преобразует блоки руд и необработанных рудных блоков в нормальные предметы добычи 1.21.11,
     * чтобы уголь всегда падал углём (COAL), а металлы — красивой рудой (RAW_IRON, RAW_COPPER, RAW_GOLD).
     */
    public static String normalizeDropMaterial(String raw) {
        if (raw == null) return "";
        String m = raw.trim().toUpperCase(Locale.ROOT);
        return switch (m) {
            case "COAL_ORE", "DEEPSLATE_COAL_ORE" -> "COAL";
            case "COPPER_ORE", "DEEPSLATE_COPPER_ORE", "RAW_COPPER_BLOCK" -> "RAW_COPPER";
            case "IRON_ORE", "DEEPSLATE_IRON_ORE", "RAW_IRON_BLOCK" -> "RAW_IRON";
            case "GOLD_ORE", "DEEPSLATE_GOLD_ORE", "RAW_GOLD_BLOCK" -> "RAW_GOLD";
            case "LAPIS_ORE", "DEEPSLATE_LAPIS_ORE" -> "LAPIS_LAZULI";
            case "REDSTONE_ORE", "DEEPSLATE_REDSTONE_ORE" -> "REDSTONE";
            case "DIAMOND_ORE", "DEEPSLATE_DIAMOND_ORE" -> "DIAMOND";
            case "EMERALD_ORE", "DEEPSLATE_EMERALD_ORE" -> "EMERALD";
            case "NETHER_QUARTZ_ORE" -> "QUARTZ";
            case "NETHER_GOLD_ORE" -> "GOLD_NUGGET";
            case "ANCIENT_DEBRIS" -> "NETHERITE_SCRAP";
            default -> m;
        };
    }

    /**
     * Сбалансированный пресет лута по умолчанию под Paper 1.21.11 (9 предметов, сумма весов = 1.00, без *_ORE).
     */
    public static List<LootEntry> defaultMinePreset121() {
        return List.of(
                new LootEntry("COBBLESTONE", 2, 6, 0.30),
                new LootEntry("COAL", 1, 4, 0.25),
                new LootEntry("RAW_COPPER", 1, 4, 0.12),
                new LootEntry("RAW_IRON", 1, 3, 0.10),
                new LootEntry("RAW_GOLD", 1, 2, 0.06),
                new LootEntry("REDSTONE", 2, 6, 0.06),
                new LootEntry("LAPIS_LAZULI", 2, 6, 0.05),
                new LootEntry("DIAMOND", 1, 1, 0.04),
                new LootEntry("EMERALD", 1, 1, 0.02)
        );
    }
}

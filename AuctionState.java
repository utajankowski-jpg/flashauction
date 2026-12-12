package de.meinechickens.flashauction;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Alle Daten der laufenden Auktion. Alles bleibt auf deinem PC. */
public final class AuctionState {
    private AuctionState() {}

    // ---------- Einstellungen (config/flashauction.json) ----------
    public static class Config {
        /** Gruppe 1 = Betrag, Gruppe 2 = Name des Zahlers. Bei anderem Meldungstext hier anpassen. */
        public String payRegex =
                "(?i)^[^:>\\[\\]]{0,24}?du hast\\s+\\$?\\s*([0-9][0-9.,]*\\s?[kmb]?)\\s*\\$?\\s+von\\s+(.+?)\\s+erhalten";
        public String currencySymbol = "$";
        /** Gewinner am Ende automatisch in den oeffentlichen Chat schreiben. */
        public boolean announceWinnerInChat = true;
        /** Jeden neuen Fuehrenden in den oeffentlichen Chat schreiben. */
        public boolean announceLeaderInChat = false;
    }

    public static final class Payment {
        public String name;
        public long amount;
        public long time;
    }

    private static final class Saved {
        boolean exists, active;
        String title, winnerName, itemId;
        int itemCount;
        long end;
        Map<String, Long> totals = new LinkedHashMap<>();
        Map<String, String> display = new HashMap<>();
        Map<String, Long> last = new HashMap<>();
        List<Payment> history = new ArrayList<>();
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public static Config config = new Config();
    private static Pattern payPattern;

    public static boolean exists;      // es gibt eine (laufende oder beendete) Auktion
    public static boolean active;
    public static String title = "";
    public static String winnerName;   // nach dem Ende
    public static ItemStack item = ItemStack.EMPTY;
    public static long end;
    public static final Map<String, Long> totals = new LinkedHashMap<>();   // Schluessel = Name klein
    public static final Map<String, String> display = new HashMap<>();
    public static final Map<String, Long> last = new HashMap<>();
    public static final List<Payment> history = new ArrayList<>();

    private static String lastMsg = "";
    private static long lastMsgTime;

    // ---------- Betraege ----------

    public static long parseAmount(String in) {
        String s = in.trim().toLowerCase(Locale.ROOT).replace(" ", "");
        long mult = 1;
        char c = s.isEmpty() ? ' ' : s.charAt(s.length() - 1);
        if (c == 'k') mult = 1_000L;
        else if (c == 'm') mult = 1_000_000L;
        else if (c == 'b') mult = 1_000_000_000L;
        if (mult > 1) s = s.substring(0, s.length() - 1).replace(',', '.');
        else if (s.matches("\\d{1,3}([.,]\\d{3})+")) s = s.replaceAll("[.,]", ""); // 1.500 -> 1500
        else s = s.replace(',', '.');
        try {
            BigDecimal v = new BigDecimal(s).multiply(BigDecimal.valueOf(mult));
            if (v.signum() == 0 || v.abs().compareTo(BigDecimal.valueOf(Long.MAX_VALUE / 4)) > 0) return 0;
            return v.longValue();
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    public static String fmt(long v) {
        String r;
        long a = Math.abs(v);
        if (a >= 1_000_000_000L) r = trim(v / 1_000_000_000.0) + "b";
        else if (a >= 1_000_000L) r = trim(v / 1_000_000.0) + "m";
        else if (a >= 1_000L) r = trim(v / 1_000.0) + "k";
        else r = String.valueOf(v);
        return r + config.currencySymbol;
    }

    private static String trim(double d) {
        return String.format(Locale.US, "%.2f", d).replaceAll("0+$", "").replaceAll("\\.$", "");
    }

    // ---------- Rangliste ----------

    public static List<Map.Entry<String, Long>> ranking() {
        List<Map.Entry<String, Long>> list = new ArrayList<>(totals.entrySet());
        list.sort((x, y) -> {
            int c = Long.compare(y.getValue(), x.getValue());
            if (c != 0) return c;
            return Long.compare(last.getOrDefault(x.getKey(), 0L), last.getOrDefault(y.getKey(), 0L));
        });
        return list;
    }

    public static String leaderKey() {
        List<Map.Entry<String, Long>> r = ranking();
        return r.isEmpty() ? null : r.get(0).getKey();
    }

    public static String nameOf(String key) {
        return display.getOrDefault(key, key);
    }

    public static long sum() {
        long s = 0;
        for (long v : totals.values()) s += v;
        return s;
    }

    // ---------- Steuerung ----------

    public static void start(MinecraftClient mc, int minutes, String t) {
        totals.clear();
        display.clear();
        last.clear();
        history.clear();
        winnerName = null;
        // Das Item bleibt im Inventar - es wird nur kopiert, damit es im Menue angezeigt werden kann.
        item = mc.player == null ? ItemStack.EMPTY : mc.player.getMainHandStack().copy();
        if (t == null || t.isBlank()) t = item.isEmpty() ? "Auktion" : item.getName().getString();
        title = t.trim();
        end = System.currentTimeMillis() + minutes * 60_000L;
        exists = true;
        active = true;
        save();
    }

    public static void finish(MinecraftClient mc, boolean cancelled) {
        if (!active) return;
        active = false;
        String key = cancelled ? null : leaderKey();
        winnerName = key == null ? null : nameOf(key);
        save();
        if (mc.player == null) return;
        if (cancelled) {
            say(mc, "Auktion abgebrochen.", Formatting.GRAY);
        } else if (key == null) {
            say(mc, "Auktion beendet - es gab keine Zahlungen.", Formatting.GRAY);
        } else {
            String itemName = item.isEmpty() ? title : item.getName().getString();
            say(mc, "GEWINNER: " + winnerName + " mit " + fmt(totals.get(key)) + "! Gib ihm: " + itemName,
                    Formatting.GOLD);
            if (config.announceWinnerInChat) announceWinner(mc);
        }
    }

    public static void announceWinner(MinecraftClient mc) {
        if (mc.player == null || winnerName == null) return;
        Long total = totals.get(winnerName.toLowerCase(Locale.ROOT));
        mc.player.networkHandler.sendChatMessage("Auktion beendet! Gewinner: " + winnerName + " mit "
                + fmt(total == null ? 0 : total) + " - Glueckwunsch! (" + title + ")");
    }

    public static void tick(MinecraftClient mc) {
        if (active && mc.player != null && System.currentTimeMillis() >= end) finish(mc, false);
    }

    // ---------- Chat mitlesen ----------

    public static void onChat(String raw) {
        if (!active) return;
        String s = raw.replaceAll("§.", "").trim();
        long now = System.currentTimeMillis();
        if (s.equals(lastMsg) && now - lastMsgTime < 300) return; // doppelte Meldung
        lastMsg = s;
        lastMsgTime = now;
        if (now >= end) return;
        Pattern p = pattern();
        if (p == null) return;
        Matcher m = p.matcher(s);
        if (!m.find()) return;
        long amount = parseAmount(m.group(1));
        if (amount <= 0) return;
        String[] tok = m.group(2).trim().split("\\s+");
        String name = tok[tok.length - 1].replaceAll("[^A-Za-z0-9_]", "");
        if (name.isEmpty()) return;
        add(MinecraftClient.getInstance(), name, amount);
    }

    private static Pattern pattern() {
        if (payPattern == null) {
            try {
                payPattern = Pattern.compile(config.payRegex);
            } catch (Exception e) {
                System.err.println("[FlashAuction] Ungueltiger payRegex in der Config: " + e.getMessage());
                return null;
            }
        }
        return payPattern;
    }

    /** Zahlung buchen (auch fuer /fa add). Negative Betraege korrigieren. */
    public static void add(MinecraftClient mc, String name, long amount) {
        String key = name.toLowerCase(Locale.ROOT);
        String prevLeader = leaderKey();
        long now = System.currentTimeMillis();
        totals.merge(key, amount, Long::sum);
        display.put(key, name);
        last.put(key, now);
        Payment pay = new Payment();
        pay.name = name;
        pay.amount = amount;
        pay.time = now;
        history.add(pay);
        if (history.size() > 300) history.remove(0);
        if (totals.get(key) <= 0) {
            totals.remove(key);
            last.remove(key);
        }
        save();
        if (mc != null && mc.player != null) {
            say(mc, name + " hat " + fmt(amount) + " ueberwiesen (gesamt " + fmt(totals.getOrDefault(key, 0L)) + ")",
                    Formatting.YELLOW);
            String nl = leaderKey();
            if (nl != null && !nl.equals(prevLeader)) {
                say(mc, nameOf(nl) + " fuehrt jetzt mit " + fmt(totals.get(nl)) + "!", Formatting.GOLD);
                if (config.announceLeaderInChat) {
                    mc.player.networkHandler.sendChatMessage("Auktion: " + nameOf(nl) + " fuehrt jetzt mit "
                            + fmt(totals.get(nl)) + "!");
                }
            }
        }
    }

    public static void say(MinecraftClient mc, String text, Formatting color) {
        if (mc.player != null) {
            mc.player.sendMessage(Text.literal("[Auktion] ").formatted(Formatting.GOLD)
                    .append(Text.literal(text).formatted(color)), false);
        }
    }

    // ---------- Speichern / Laden ----------

    private static Path dir() {
        return FabricLoader.getInstance().getConfigDir();
    }

    public static void loadConfig() {
        Path f = dir().resolve("flashauction.json");
        try {
            if (Files.exists(f)) {
                Config c = GSON.fromJson(Files.readString(f), Config.class);
                if (c != null) config = c;
            } else {
                Files.writeString(f, GSON.toJson(config));
            }
        } catch (Exception e) {
            System.err.println("[FlashAuction] Config konnte nicht gelesen werden: " + e.getMessage());
        }
        payPattern = null;
    }

    public static void save() {
        Saved s = new Saved();
        s.exists = exists;
        s.active = active;
        s.title = title;
        s.winnerName = winnerName;
        s.end = end;
        if (!item.isEmpty()) {
            s.itemId = Registries.ITEM.getId(item.getItem()).toString();
            s.itemCount = item.getCount();
        }
        s.totals.putAll(totals);
        s.display.putAll(display);
        s.last.putAll(last);
        s.history.addAll(history);
        try {
            Files.writeString(dir().resolve("flashauction-state.json"), GSON.toJson(s));
        } catch (IOException e) {
            System.err.println("[FlashAuction] Speichern fehlgeschlagen: " + e.getMessage());
        }
    }

    public static void load() {
        Path f = dir().resolve("flashauction-state.json");
        if (!Files.exists(f)) return;
        try {
            Saved s = GSON.fromJson(Files.readString(f), Saved.class);
            if (s == null) return;
            exists = s.exists;
            active = s.active;
            title = s.title == null ? "" : s.title;
            winnerName = s.winnerName;
            end = s.end;
            if (s.itemId != null) {
                item = new ItemStack(Registries.ITEM.get(Identifier.of(s.itemId)), Math.max(1, s.itemCount));
            }
            totals.putAll(s.totals);
            display.putAll(s.display);
            last.putAll(s.last);
            history.addAll(s.history);
        } catch (Exception e) {
            System.err.println("[FlashAuction] Laden fehlgeschlagen: " + e.getMessage());
        }
    }
}

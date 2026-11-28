package me.oivoid.voidraces;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.meta.ItemMeta;
import java.util.*;

public class Menus {
    public static class MenuHolder implements InventoryHolder {
        public final String type;
        public String arg = "";
        public int page = 0;
        public Inventory inv;
        public MenuHolder(String type) { this.type = type; }
        @Override public Inventory getInventory() { return inv; }
    }

    private static final String TITLE = "<gradient:#c084fc:#6366f1><bold>✦ VoidRaces ✦</bold></gradient>";
    private static final int[] PICK_SLOTS = {10,11,12,13,14,15,16,19,20,21,22,23,24,25,28,29,30,31,32,33,34,37,38,39,40,41,42,43};
    private final VoidRaces pl;

    public Menus(VoidRaces pl) { this.pl = pl; }

    private ItemStack it(Material m, String name, List<String> lore, boolean glow) {
        ItemStack i = new ItemStack(m);
        ItemMeta mt = i.getItemMeta();
        mt.displayName(VoidRaces.c(name));
        if (lore != null) {
            List<Component> l = new ArrayList<>();
            for (String s : lore) l.add(VoidRaces.c(s));
            mt.lore(l);
        }
        mt.addItemFlags(ItemFlag.values());
        if (glow) mt.setEnchantmentGlintOverride(true);
        i.setItemMeta(mt);
        return i;
    }

    private Inventory make(MenuHolder h, int size, String title) {
        Inventory inv = Bukkit.createInventory(h, size, VoidRaces.c(title));
        h.inv = inv;
        return inv;
    }

    private void frame(Inventory inv) {
        int rows = inv.getSize() / 9;
        for (int i = 0; i < inv.getSize(); i++) {
            int r = i / 9, col = i % 9;
            boolean edge = r == 0 || r == rows - 1 || col == 0 || col == 8;
            Material m = edge ? ((i % 2 == 0) ? Material.PURPLE_STAINED_GLASS_PANE : Material.MAGENTA_STAINED_GLASS_PANE) : Material.BLACK_STAINED_GLASS_PANE;
            inv.setItem(i, it(m, " ", null, false));
        }
    }

    private String bar(double f, int n) {
        int on = (int) Math.round(Math.max(0, Math.min(1, f)) * n);
        StringBuilder b = new StringBuilder("&d");
        for (int i = 0; i < n; i++) { if (i == on) b.append("&8"); b.append("▮"); }
        return b.toString();
    }

    private List<String> raceLore(Race r) {
        List<String> l = new ArrayList<>();
        l.add("&8Tier &f" + r.tier + "&8/&f" + r.max);
        l.add(" ");
        if (r.vant.isEmpty() && r.desv.isEmpty()) l.add("&7Sem efeitos passivos listados.");
        if (!r.vant.isEmpty()) { l.add("&a&lVantagens:"); l.addAll(r.vant); }
        if (!r.desv.isEmpty()) { l.add("&c&lDesvantagens:"); l.addAll(r.desv); }
        l.add(" ");
        l.add("&d✦ Poder: &f" + Powers.label(r.power));
        l.add("&7" + Powers.describe(r.power));
        l.add("&8(Shift + Botão Direito)");
        return l;
    }

    public void openMain(Player p) {
        VoidRaces.PD d = pl.pd(p);
        Race r = pl.raceOf(p);
        if (r == null) { openPick(p, 0, "PICK"); return; }
        MenuHolder h = new MenuHolder("MAIN");
        Inventory inv = make(h, 54, TITLE + " <dark_gray>• Evolução");
        frame(inv);

        List<String> cl = new ArrayList<>();
        cl.add("&7Nível: &f" + d.level + "&8/&f" + pl.getConfig().getInt("niveis.maximo", 100));
        cl.add(bar(d.level >= pl.getConfig().getInt("niveis.maximo", 100) ? 1 : d.xp / pl.xpNeeded(d.level), 20));
        cl.add("&7XP: &f" + (int) d.xp + "&8/&f" + pl.xpNeeded(d.level));
        cl.add("&7Essência: &d" + d.essence + " ✦");
        cl.add(" ");
        cl.addAll(raceLore(r));
        inv.setItem(4, it(r.icon, r.color + "&l" + r.name, cl, true));

        List<Race> fam = pl.families.get(r.family);
        int n = fam.size();
        for (int i = 0; i < n; i++) {
            Race x = fam.get(i);
            int slot = 22 + (int) Math.round(2 * (i - (n - 1) / 2.0));
            List<String> l = new ArrayList<>();
            boolean cur = x.tier == r.tier;
            if (cur) l.add("&a✔ Forma atual");
            else if (x.tier < r.tier) l.add("&7Forma anterior");
            else if (x.tier == r.tier + 1) l.add("&e➜ Próxima evolução");
            else l.add("&c✖ Bloqueada");
            l.add(" ");
            l.addAll(raceLore(x));
            inv.setItem(slot, it(x.icon, x.color + "&l" + x.name, l, cur));
            if (i < n - 1) inv.setItem(slot + 1, it(x.tier < r.tier ? Material.LIME_STAINED_GLASS_PANE : Material.GRAY_STAINED_GLASS_PANE, "&8▶", null, false));
        }

        Race nx = pl.next(r);
        List<String> el = new ArrayList<>();
        if (nx == null) {
            el.add("&6Você alcançou a forma final!");
            inv.setItem(31, it(Material.DRAGON_EGG, "&6&l★ Forma Final ★", el, true));
        } else {
            boolean lvl = d.level >= pl.reqLevel(r), ess = d.essence >= pl.cost(r), cd = pl.cdLeft(d) == 0;
            el.add("&7Evoluir para: " + nx.display());
            el.add(" ");
            el.add((lvl ? "&a✔" : "&c✖") + " &7Nível &f" + pl.reqLevel(r) + " &8(você: " + d.level + ")");
            el.add((ess ? "&a✔" : "&c✖") + " &7Essência &d" + pl.cost(r) + " ✦ &8(você: " + d.essence + ")");
            el.add((cd ? "&a✔" : "&c✖") + " &7Cooldown" + (cd ? "" : " &8(" + (pl.cdLeft(d) / 1000 + 1) + "s)"));
            el.add(" ");
            el.add(lvl && ess && cd ? "&a▶ Clique para evoluir!" : "&cRequisitos não cumpridos.");
            inv.setItem(31, it(lvl && ess && cd ? Material.NETHER_STAR : Material.BARRIER, (lvl && ess && cd ? "&a&l" : "&c&l") + "✦ EVOLUIR", el, lvl && ess && cd));
        }

        inv.setItem(38, it(Material.ENDER_PEARL, "&5&lTransmutação", List.of("&7Troque para a forma base de", "&7outra raça.", " ", "&7Custo: &d" + pl.getConfig().getInt("evolucao.custo_transmutacao", 500) + " ✦", "&c⚠ Reseta nível e XP.", " ", "&e▶ Clique para escolher"), false));
        inv.setItem(40, it(Material.AMETHYST_SHARD, "&d&lEssência Racial", List.of("&7Saldo: &d" + d.essence + " ✦", " ", "&7Ganhe matando monstros, jogadores", "&7e coletando a recompensa diária."), false));
        long left = 24 * 3600000L - (System.currentTimeMillis() - d.lastDaily);
        inv.setItem(42, it(left <= 0 ? Material.CHEST_MINECART : Material.MINECART, left <= 0 ? "&6&lRecompensa Diária" : "&7&lRecompensa Diária",
                List.of(left <= 0 ? "&a▶ Clique para coletar &d+" + pl.getConfig().getInt("essencia.diaria", 50) + " ✦" : "&cDisponível em &f" + (left / 3600000 + 1) + "h"), left <= 0));

        inv.setItem(45, it(Material.BOOK, "&b&lLinhagem", linhagem(d), false));
        inv.setItem(49, it(Material.GOLD_INGOT, "&6&lRanking de Níveis", ranking(), false));
        inv.setItem(53, it(Material.BARRIER, "&c&lFechar", null, false));
        p.openInventory(inv);
    }

    private List<String> linhagem(VoidRaces.PD d) {
        List<String> l = new ArrayList<>();
        int i = 1;
        for (String id : d.lineage) { Race x = pl.races.get(id); if (x != null) l.add("&8" + (i++) + ". " + x.display()); }
        if (l.isEmpty()) l.add("&7Vazia.");
        l.add(" ");
        l.add("&7Raças descobertas: &f" + d.disc.size() + "&8/&f" + pl.families.size());
        return l;
    }

    private List<String> ranking() {
        List<Map.Entry<UUID, VoidRaces.PD>> list = new ArrayList<>(pl.data.entrySet());
        list.removeIf(e -> e.getValue().race.isEmpty());
        list.sort((a, b) -> b.getValue().level != a.getValue().level ? b.getValue().level - a.getValue().level : Double.compare(b.getValue().xp, a.getValue().xp));
        List<String> l = new ArrayList<>();
        for (int i = 0; i < Math.min(10, list.size()); i++) {
            VoidRaces.PD x = list.get(i).getValue();
            Race r = pl.races.get(x.race);
            l.add("&e#" + (i + 1) + " &f" + x.name + " &7- &dLv " + x.level + (r != null ? " &8(" + r.display() + "&8)" : ""));
        }
        if (l.isEmpty()) l.add("&7Ninguém ainda.");
        return l;
    }

    public void openPick(Player p, int page, String mode) {
        Race cur = pl.raceOf(p);
        List<Race> bases = new ArrayList<>();
        for (List<Race> f : pl.families.values()) if (cur == null || !f.get(0).family.equals(cur.family)) bases.add(f.get(0));
        MenuHolder h = new MenuHolder("PICK");
        h.arg = mode;
        h.page = page;
        int pages = Math.max(1, (bases.size() + PICK_SLOTS.length - 1) / PICK_SLOTS.length);
        Inventory inv = make(h, 54, TITLE + " <dark_gray>• " + (mode.equals("TRANS") ? "Transmutação" : "Escolha sua Raça") + " <gray>(" + (page + 1) + "/" + pages + ")");
        frame(inv);
        for (int i = 0; i < PICK_SLOTS.length; i++) {
            int idx = page * PICK_SLOTS.length + i;
            if (idx >= bases.size()) { inv.setItem(PICK_SLOTS[i], null); continue; }
            Race r = bases.get(idx);
            List<String> l = new ArrayList<>();
            l.add("&7Evolução: ");
            for (Race x : pl.families.get(r.family)) l.add("&8 ▸ " + x.display());
            l.add(" ");
            l.addAll(raceLore(r));
            l.add(" ");
            l.add("&e▶ Clique para selecionar");
            inv.setItem(PICK_SLOTS[i], it(r.icon, r.color + "&l" + r.name, l, false));
        }
        if (page > 0) inv.setItem(48, it(Material.ARROW, "&e◀ Página anterior", null, false));
        if (page < pages - 1) inv.setItem(50, it(Material.ARROW, "&ePróxima página ▶", null, false));
        inv.setItem(49, it(Material.BARRIER, cur == null ? "&c&lFechar" : "&c&lVoltar", null, false));
        p.openInventory(inv);
    }

    private void openConfirm(Player p, String action, Race r) {
        MenuHolder h = new MenuHolder("CONFIRM");
        h.arg = action;
        Inventory inv = make(h, 27, TITLE + " <dark_gray>• Confirmar");
        frame(inv);
        List<String> l = raceLore(r);
        if (action.startsWith("TRANS")) { l.add(" "); l.add("&c⚠ Custa &d" + pl.getConfig().getInt("evolucao.custo_transmutacao", 500) + " ✦ &ce reseta nível/XP."); }
        inv.setItem(13, it(r.icon, r.color + "&l" + r.name, l, true));
        inv.setItem(11, it(Material.LIME_CONCRETE, "&a&l✔ CONFIRMAR", null, false));
        inv.setItem(15, it(Material.RED_CONCRETE, "&c&l✖ CANCELAR", null, false));
        p.openInventory(inv);
    }

    public void click(Player p, MenuHolder h, int slot) {
        p.playSound(p.getLocation(), "minecraft:ui.button.click", 0.6f, 1.4f);
        switch (h.type) {
            case "MAIN" -> {
                VoidRaces.PD d = pl.pd(p);
                Race r = pl.raceOf(p);
                if (slot == 53) p.closeInventory();
                else if (slot == 38) openPick(p, 0, "TRANS");
                else if (slot == 31 && r != null && pl.next(r) != null) openConfirm(p, "EVOLVE", pl.next(r));
                else if (slot == 42) {
                    if (System.currentTimeMillis() - d.lastDaily >= 24 * 3600000L) {
                        d.lastDaily = System.currentTimeMillis();
                        int v = pl.getConfig().getInt("essencia.diaria", 50);
                        d.essence += v;
                        pl.msg(p, "&aRecompensa diária: &d+" + v + " ✦ essência");
                        p.playSound(p.getLocation(), "minecraft:entity.experience_orb.pickup", 1f, 1f);
                        openMain(p);
                    }
                }
            }
            case "PICK" -> {
                if (slot == 49) { if (pl.raceOf(p) == null) p.closeInventory(); else openMain(p); return; }
                if (slot == 48 && h.page > 0) { openPick(p, h.page - 1, h.arg); return; }
                if (slot == 50) { openPick(p, h.page + 1, h.arg); return; }
                for (int i = 0; i < PICK_SLOTS.length; i++) {
                    if (PICK_SLOTS[i] != slot) continue;
                    ItemStack st = h.inv.getItem(slot);
                    if (st == null || st.getType() == Material.AIR || st.getType() == Material.BLACK_STAINED_GLASS_PANE) return;
                    Race cur = pl.raceOf(p);
                    int idx = h.page * PICK_SLOTS.length + i, k = 0;
                    for (List<Race> f : pl.families.values()) {
                        if (cur != null && f.get(0).family.equals(cur.family)) continue;
                        if (k++ == idx) { openConfirm(p, (h.arg.equals("TRANS") ? "TRANS:" : "PICK:") + f.get(0).id, f.get(0)); return; }
                    }
                }
            }
            case "CONFIRM" -> {
                if (slot == 15) { openMain(p); return; }
                if (slot != 11) return;
                p.closeInventory();
                if (h.arg.equals("EVOLVE")) pl.evolve(p);
                else if (h.arg.startsWith("TRANS:")) pl.choose(p, h.arg.substring(6), true);
                else if (h.arg.startsWith("PICK:")) pl.choose(p, h.arg.substring(5), false);
            }
            default -> {}
        }
    }
}

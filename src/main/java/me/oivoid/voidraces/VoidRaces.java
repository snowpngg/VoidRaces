package me.oivoid.voidraces;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.title.Title;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.command.*;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import java.io.File;
import java.time.Duration;
import java.util.*;

public final class VoidRaces extends JavaPlugin implements Listener, TabExecutor {
    public static final MiniMessage MM = MiniMessage.miniMessage();
    public static final LegacyComponentSerializer LG = LegacyComponentSerializer.legacyAmpersand();

    public final Map<String, Race> races = new LinkedHashMap<>();
    public final Map<String, List<Race>> families = new LinkedHashMap<>();
    public final Map<UUID, PD> data = new HashMap<>();
    private final Map<UUID, Long> powerCd = new HashMap<>();
    private final Set<UUID> notified = new HashSet<>();
    private File dataFile;
    private NamespacedKey healthKey;
    public Menus menus;

    public static class PD {
        public String name = "", race = "";
        public int level = 1, essence = 0;
        public double xp = 0;
        public long lastEvolve = 0, lastDaily = 0;
        public Set<String> disc = new LinkedHashSet<>();
        public List<String> lineage = new ArrayList<>();
    }

    public static Component c(String s) {
        Component k = s.startsWith("<") ? MM.deserialize(s) : LG.deserialize(s);
        return k.decoration(TextDecoration.ITALIC, false);
    }

    public String pre() { return getConfig().getString("prefixo", "&d[VoidRaces] &7"); }
    public void msg(CommandSender s, String m) { s.sendMessage(c(pre() + m)); }

    @Override
    public void onEnable() {
        saveDefaultConfig();
        if (!new File(getDataFolder(), "races.yml").exists()) saveResource("races.yml", false);
        healthKey = new NamespacedKey(this, "race_hearts");
        dataFile = new File(getDataFolder(), "data.yml");
        loadRaces();
        loadData();
        menus = new Menus(this);
        Bukkit.getPluginManager().registerEvents(this, this);
        for (String n : new String[]{"raca", "voidraces"}) {
            PluginCommand pc = getCommand(n);
            if (pc != null) { pc.setExecutor(this); pc.setTabCompleter(this); }
        }
        new BukkitRunnable() { public void run() { for (Player p : Bukkit.getOnlinePlayers()) passives(p); } }.runTaskTimer(this, 40L, 40L);
        new BukkitRunnable() {
            public void run() {
                for (Player p : Bukkit.getOnlinePlayers()) {
                    PD d = pd(p);
                    if (raceOf(p) == null) continue;
                    addXp(p, getConfig().getDouble("niveis.xp_por_minuto", 2));
                    checkNotify(p);
                }
            }
        }.runTaskTimer(this, 1200L, 1200L);
        new BukkitRunnable() { public void run() { saveData(); } }.runTaskTimer(this, 6000L, 6000L);
        for (Player p : Bukkit.getOnlinePlayers()) { pd(p).name = p.getName(); applyRace(p); }
        getLogger().info("VoidRaces ativado com " + races.size() + " raças. Criado por oiVoid.");
    }

    @Override
    public void onDisable() {
        for (Player p : Bukkit.getOnlinePlayers()) clearHealth(p);
        saveData();
    }

    // ───────── dados ─────────
    public void loadRaces() {
        races.clear();
        families.clear();
        YamlConfiguration y = YamlConfiguration.loadConfiguration(new File(getDataFolder(), "races.yml"));
        ConfigurationSection s = y.getConfigurationSection("races");
        if (s == null) return;
        for (String id : s.getKeys(false)) {
            ConfigurationSection k = s.getConfigurationSection(id);
            if (k == null) continue;
            Race r = new Race();
            r.id = id;
            r.name = k.getString("name", id);
            r.color = k.getString("color", "&f");
            r.family = k.getString("family", id);
            Material m = Material.matchMaterial(k.getString("icon", "PAPER"));
            r.icon = m == null ? Material.PAPER : m;
            r.power = k.getString("power", "DASH").toUpperCase();
            r.hearts = k.getDouble("hearts", 0);
            r.passives = k.getStringList("passives");
            r.vant = k.getStringList("vant");
            r.desv = k.getStringList("desv");
            List<Race> f = families.computeIfAbsent(r.family, x -> new ArrayList<>());
            f.add(r);
            r.tier = f.size();
            races.put(id, r);
        }
        for (List<Race> f : families.values()) for (Race r : f) r.max = f.size();
    }

    private void loadData() {
        data.clear();
        YamlConfiguration y = YamlConfiguration.loadConfiguration(dataFile);
        ConfigurationSection s = y.getConfigurationSection("players");
        if (s == null) return;
        for (String u : s.getKeys(false)) {
            ConfigurationSection k = s.getConfigurationSection(u);
            if (k == null) continue;
            PD d = new PD();
            d.name = k.getString("name", "");
            d.race = k.getString("race", "");
            d.level = k.getInt("level", 1);
            d.xp = k.getDouble("xp", 0);
            d.essence = k.getInt("essence", 0);
            d.lastEvolve = k.getLong("lastEvolve", 0);
            d.lastDaily = k.getLong("lastDaily", 0);
            d.disc.addAll(k.getStringList("disc"));
            d.lineage.addAll(k.getStringList("lineage"));
            try { data.put(UUID.fromString(u), d); } catch (IllegalArgumentException ignored) {}
        }
    }

    public void saveData() {
        YamlConfiguration y = new YamlConfiguration();
        for (Map.Entry<UUID, PD> e : data.entrySet()) {
            String b = "players." + e.getKey() + ".";
            PD d = e.getValue();
            y.set(b + "name", d.name);
            y.set(b + "race", d.race);
            y.set(b + "level", d.level);
            y.set(b + "xp", d.xp);
            y.set(b + "essence", d.essence);
            y.set(b + "lastEvolve", d.lastEvolve);
            y.set(b + "lastDaily", d.lastDaily);
            y.set(b + "disc", new ArrayList<>(d.disc));
            y.set(b + "lineage", d.lineage);
        }
        try { y.save(dataFile); } catch (Exception ex) { getLogger().warning("Falha ao salvar data.yml: " + ex.getMessage()); }
    }

    public PD pd(Player p) { return data.computeIfAbsent(p.getUniqueId(), k -> { PD d = new PD(); d.name = p.getName(); return d; }); }
    public Race raceOf(Player p) { PD d = data.get(p.getUniqueId()); return d == null || d.race.isEmpty() ? null : races.get(d.race); }
    public Race next(Race r) { List<Race> f = families.get(r.family); return f != null && r.tier < f.size() ? f.get(r.tier) : null; }
    public int reqLevel(Race r) { return getConfig().getInt("evolucao.nivel_minimo", 30) * r.tier; }
    public int cost(Race r) { return getConfig().getInt("evolucao.custo", 100) * r.tier; }
    public long cdLeft(PD d) { return Math.max(0, getConfig().getLong("evolucao.cooldown_minutos", 10) * 60000L - (System.currentTimeMillis() - d.lastEvolve)); }
    public int xpNeeded(int level) { return 40 + level * 20; }
    public boolean canEvolve(PD d) {
        Race r = races.get(d.race);
        if (r == null) return false;
        Race n = next(r);
        return n != null && d.level >= reqLevel(r) && d.essence >= cost(r) && cdLeft(d) == 0;
    }

    // ───────── atributos / passivos ─────────
    private void clearHealth(Player p) {
        AttributeInstance a = p.getAttribute(Attribute.MAX_HEALTH);
        if (a == null) return;
        for (AttributeModifier m : new ArrayList<>(a.getModifiers())) if (healthKey.equals(m.getKey())) a.removeModifier(m);
    }

    public void applyRace(Player p) {
        clearHealth(p);
        Race r = raceOf(p);
        if (r == null) return;
        AttributeInstance a = p.getAttribute(Attribute.MAX_HEALTH);
        if (a != null && r.hearts != 0) a.addModifier(new AttributeModifier(healthKey, r.hearts * 2, AttributeModifier.Operation.ADD_NUMBER));
    }

    private void passives(Player p) {
        Race r = raceOf(p);
        if (r == null) return;
        long t = p.getWorld().getTime();
        boolean night = t >= 13000 && t < 23000;
        for (String s : r.passives) {
            String[] a = s.split(":");
            int i = 0;
            String cond = "";
            if (a[0].equalsIgnoreCase("N") || a[0].equalsIgnoreCase("D")) { cond = a[0].toUpperCase(); i = 1; }
            if (cond.equals("N") && !night) continue;
            if (cond.equals("D") && night) continue;
            if (a.length <= i) continue;
            PotionEffectType type = Registry.EFFECT.get(NamespacedKey.minecraft(a[i].toLowerCase()));
            if (type == null) continue;
            int amp = 0;
            try { if (a.length > i + 1) amp = Integer.parseInt(a[i + 1].trim()); } catch (NumberFormatException ignored) {}
            if (amp < 0) continue;
            if (r.tier >= 3 && amp >= 1) amp = Math.min(4, amp + 1);
            p.addPotionEffect(new PotionEffect(type, 260, amp, true, false, true));
        }
    }

    // ───────── progressão ─────────
    public void addXp(Player p, double amt) {
        PD d = pd(p);
        int max = getConfig().getInt("niveis.maximo", 100);
        if (d.level >= max) return;
        d.xp += amt;
        boolean up = false;
        while (d.level < max && d.xp >= xpNeeded(d.level)) { d.xp -= xpNeeded(d.level); d.level++; up = true; }
        if (up) {
            p.showTitle(Title.title(c("<gradient:#f0abfc:#a78bfa><bold>NÍVEL " + d.level + "</bold></gradient>"), c("&7Sua raça está mais forte!"),
                    Title.Times.times(Duration.ofMillis(200), Duration.ofSeconds(2), Duration.ofMillis(500))));
            p.playSound(p.getLocation(), "minecraft:entity.player.levelup", 1f, 1.2f);
            checkNotify(p);
        }
    }

    public void giveEssence(Player p, int n) {
        pd(p).essence += n;
        p.sendActionBar(c("&d+" + n + " ✦ Essência &8(&f" + pd(p).essence + "&8)"));
    }

    private void checkNotify(Player p) {
        PD d = pd(p);
        if (canEvolve(d)) {
            if (notified.add(p.getUniqueId())) {
                msg(p, "&aVocê pode evoluir! &7Use &d/evoluir &7para abrir o menu.");
                p.playSound(p.getLocation(), "minecraft:block.note_block.pling", 1f, 1.6f);
            }
        } else notified.remove(p.getUniqueId());
    }

    public boolean evolve(Player p) {
        PD d = pd(p);
        Race r = races.get(d.race);
        Race n = r == null ? null : next(r);
        if (n == null) { msg(p, "&cSua raça já está na forma final."); return false; }
        if (d.level < reqLevel(r)) { msg(p, "&cVocê precisa do nível &f" + reqLevel(r) + "&c."); return false; }
        if (d.essence < cost(r)) { msg(p, "&cVocê precisa de &f" + cost(r) + " &cessências."); return false; }
        if (cdLeft(d) > 0) { msg(p, "&cAguarde &f" + (cdLeft(d) / 1000 + 1) + "s &cpara evoluir novamente."); return false; }
        d.essence -= cost(r);
        d.race = n.id;
        d.lineage.add(n.id);
        d.disc.add(n.id);
        d.lastEvolve = System.currentTimeMillis();
        notified.remove(p.getUniqueId());
        applyRace(p);
        ceremony(p, n);
        saveData();
        return true;
    }

    public boolean choose(Player p, String id, boolean transmute) {
        Race base = races.get(id);
        if (base == null) return false;
        PD d = pd(p);
        if (transmute) {
            int c = getConfig().getInt("evolucao.custo_transmutacao", 500);
            if (d.essence < c) { msg(p, "&cVocê precisa de &f" + c + " &cessências."); return false; }
            d.essence -= c;
        }
        boolean fresh = d.disc.add(base.id);
        if (fresh) {
            int b = getConfig().getInt("evolucao.bonus_descoberta", 50);
            d.essence += b;
            msg(p, "&dCódex: &7nova raça descoberta! &d+" + b + " ✦ essência");
        }
        d.race = base.id;
        d.level = 1;
        d.xp = 0;
        d.lineage.clear();
        d.lineage.add(base.id);
        notified.remove(p.getUniqueId());
        applyRace(p);
        ceremony(p, base);
        saveData();
        return true;
    }

    public void ceremony(Player p, Race r) {
        p.showTitle(Title.title(c("<gradient:#f0abfc:#818cf8><bold>✦ EVOLUÇÃO ✦</bold></gradient>"), c(r.display()),
                Title.Times.times(Duration.ofMillis(300), Duration.ofSeconds(3), Duration.ofMillis(800))));
        World w = p.getWorld();
        w.playSound(p.getLocation(), "minecraft:ui.toast.challenge_complete", 1f, 1f);
        w.playSound(p.getLocation(), "minecraft:entity.lightning_bolt.thunder", 0.6f, 1.3f);
        new BukkitRunnable() {
            int t = 0;
            public void run() {
                if (!p.isOnline() || t > 50) {
                    if (p.isOnline()) {
                        w.strikeLightningEffect(p.getLocation());
                        w.spawnParticle(Particle.TOTEM_OF_UNDYING, p.getLocation().add(0, 1, 0), 120, 0.5, 1, 0.5, 0.4);
                        w.playSound(p.getLocation(), "minecraft:entity.ender_dragon.growl", 0.7f, 1.4f);
                    }
                    cancel();
                    return;
                }
                Location b = p.getLocation();
                double a = t * 0.5, y = t * 0.04;
                for (int k = 0; k < 2; k++) {
                    double ang = a + k * Math.PI;
                    w.spawnParticle(Particle.END_ROD, b.getX() + Math.cos(ang) * 1.2, b.getY() + y, b.getZ() + Math.sin(ang) * 1.2, 1, 0, 0, 0, 0);
                    w.spawnParticle(Particle.ENCHANT, b.getX() + Math.cos(ang) * 1.2, b.getY() + y, b.getZ() + Math.sin(ang) * 1.2, 2, 0.1, 0.1, 0.1, 0);
                }
                t++;
            }
        }.runTaskTimer(this, 0L, 1L);
        if (getConfig().getBoolean("anunciar_evolucao", true))
            Bukkit.broadcast(c(pre() + "&f" + p.getName() + " &7agora é " + r.display() + "&7!"));
    }

    // ───────── eventos ─────────
    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        pd(p).name = p.getName();
        applyRace(p);
        if (raceOf(p) == null && getConfig().getBoolean("abrir_menu_ao_entrar", true))
            Bukkit.getScheduler().runTaskLater(this, () -> { if (p.isOnline() && raceOf(p) == null) menus.openMain(p); }, 40L);
        else Bukkit.getScheduler().runTaskLater(this, () -> { if (p.isOnline()) checkNotify(p); }, 60L);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        clearHealth(e.getPlayer());
        notified.remove(e.getPlayer().getUniqueId());
        powerCd.remove(e.getPlayer().getUniqueId());
        saveData();
    }

    @EventHandler
    public void onKill(EntityDeathEvent e) {
        LivingEntity v = e.getEntity();
        Player k = v.getKiller();
        if (k == null || raceOf(k) == null) return;
        if (v instanceof Player) {
            addXp(k, getConfig().getDouble("niveis.xp_jogador", 25));
            giveEssence(k, getConfig().getInt("essencia.drop_jogador", 5));
            return;
        }
        double max = v.getAttribute(Attribute.MAX_HEALTH) == null ? 20 : v.getAttribute(Attribute.MAX_HEALTH).getValue();
        addXp(k, max >= 100 ? getConfig().getDouble("niveis.xp_boss", 60) : getConfig().getDouble("niveis.xp_mob", 5));
        if (v instanceof Monster || max >= 100) {
            if (new Random().nextInt(100) < getConfig().getInt("essencia.chance_mob", 60)) {
                int mn = getConfig().getInt("essencia.drop_min", 1), mx = getConfig().getInt("essencia.drop_max", 3);
                giveEssence(k, mn + new Random().nextInt(Math.max(1, mx - mn + 1)));
            }
        }
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent e) {
        if (e.getHand() != EquipmentSlot.HAND) return;
        Action a = e.getAction();
        if (a != Action.RIGHT_CLICK_AIR && a != Action.RIGHT_CLICK_BLOCK) return;
        Player p = e.getPlayer();
        if (!p.isSneaking()) return;
        if (getConfig().getBoolean("poderes.somente_mao_vazia", false) && p.getInventory().getItemInMainHand().getType() != Material.AIR) return;
        Race r = raceOf(p);
        if (r == null) return;
        long now = System.currentTimeMillis();
        long end = powerCd.getOrDefault(p.getUniqueId(), 0L);
        if (now < end) { p.sendActionBar(c("&c⏳ Poder em recarga: &f" + ((end - now) / 1000 + 1) + "s")); return; }
        int cd = Math.max(getConfig().getInt("poderes.cooldown_minimo", 6), getConfig().getInt("poderes.cooldown_base", 24) - 4 * r.tier);
        powerCd.put(p.getUniqueId(), now + cd * 1000L);
        Powers.cast(this, p, r);
        p.sendActionBar(c(r.color + "✦ " + Powers.label(r.power) + " &7ativado!"));
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof Menus.MenuHolder h)) return;
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player p)) return;
        if (e.getClickedInventory() == null || e.getClickedInventory() != e.getView().getTopInventory()) return;
        menus.click(p, h, e.getSlot());
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof Menus.MenuHolder) e.setCancelled(true);
    }

    // ───────── comandos ─────────
    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] a) {
        if (cmd.getName().equalsIgnoreCase("raca")) {
            if (s instanceof Player p) menus.openMain(p);
            else s.sendMessage("Apenas jogadores.");
            return true;
        }
        if (!s.hasPermission("voidraces.admin")) {
            if (s instanceof Player p) menus.openMain(p);
            return true;
        }
        if (a.length == 0) {
            msg(s, "&d/vr reload &8| &d/vr set <jogador> <raça> &8| &d/vr level <jogador> <n> &8| &d/vr essence <jogador> <n> &8| &d/vr reset <jogador> &8| &d/vr list");
            return true;
        }
        switch (a[0].toLowerCase()) {
            case "reload" -> { reloadConfig(); loadRaces(); for (Player p : Bukkit.getOnlinePlayers()) applyRace(p); msg(s, "&aRecarregado: " + races.size() + " raças."); }
            case "list" -> msg(s, "&7Raças: &f" + String.join("&7, &f", races.keySet()));
            case "set", "level", "essence", "reset" -> {
                if (a.length < 2) { msg(s, "&cUse /vr " + a[0] + " <jogador> ..."); return true; }
                Player t = Bukkit.getPlayerExact(a[1]);
                if (t == null) { msg(s, "&cJogador offline."); return true; }
                PD d = pd(t);
                try {
                    switch (a[0].toLowerCase()) {
                        case "set" -> {
                            Race r = races.get(a[2]);
                            if (r == null) { msg(s, "&cRaça inválida."); return true; }
                            d.race = r.id; d.disc.add(r.id); d.lineage.clear(); d.lineage.add(r.id); applyRace(t);
                        }
                        case "level" -> { d.level = Math.max(1, Math.min(getConfig().getInt("niveis.maximo", 100), Integer.parseInt(a[2]))); d.xp = 0; }
                        case "essence" -> d.essence = Math.max(0, d.essence + Integer.parseInt(a[2]));
                        default -> { d.race = ""; d.level = 1; d.xp = 0; d.lineage.clear(); applyRace(t); }
                    }
                    msg(s, "&aFeito para &f" + t.getName() + "&a.");
                    saveData();
                } catch (Exception ex) { msg(s, "&cArgumentos inválidos."); }
            }
            default -> msg(s, "&cSubcomando desconhecido.");
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender s, Command cmd, String label, String[] a) {
        List<String> o = new ArrayList<>();
        if (!cmd.getName().equalsIgnoreCase("voidraces") || !s.hasPermission("voidraces.admin")) return o;
        if (a.length == 1) o.addAll(List.of("reload", "set", "level", "essence", "reset", "list"));
        else if (a.length == 2) for (Player p : Bukkit.getOnlinePlayers()) o.add(p.getName());
        else if (a.length == 3 && a[0].equalsIgnoreCase("set")) o.addAll(races.keySet());
        String last = a[a.length - 1].toLowerCase();
        o.removeIf(x -> !x.toLowerCase().startsWith(last));
        return o;
    }
}

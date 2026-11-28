package me.oivoid.voidraces;

import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.potion.*;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;
import java.util.*;

public final class Powers {
    private Powers() {}

    public static String label(String p) {
        return switch (p) {
            case "DASH" -> "Investida";
            case "HEAL" -> "Cura Sagrada";
            case "FIREBALL" -> "Rajada de Fogo";
            case "FROST" -> "Explosão Gélida";
            case "LIGHTNING" -> "Raio Divino";
            case "SHOCKWAVE" -> "Onda de Choque";
            case "STEALTH" -> "Sombra";
            case "GUST" -> "Rajada de Vento";
            case "TOXIC" -> "Nuvem Tóxica";
            case "BITE" -> "Mordida Voraz";
            case "ROAR" -> "Rugido Ancestral";
            case "VINES" -> "Raízes Vivas";
            case "TIDAL" -> "Maré Furiosa";
            default -> p;
        };
    }

    public static String describe(String p) {
        return switch (p) {
            case "DASH" -> "Avança com velocidade extrema.";
            case "HEAL" -> "Cura você e jogadores próximos.";
            case "FIREBALL" -> "Dispara bolas de fogo em sequência.";
            case "FROST" -> "Congela e fere inimigos ao redor.";
            case "LIGHTNING" -> "Invoca um raio no alvo mirado.";
            case "SHOCKWAVE" -> "Onda que arremessa e fere inimigos.";
            case "STEALTH" -> "Fica invisível e veloz por instantes.";
            case "GUST" -> "Salta aos céus e plana suavemente.";
            case "TOXIC" -> "Envenena todos ao redor.";
            case "BITE" -> "Morde o alvo e rouba vida.";
            case "ROAR" -> "Enfraquece inimigos e te dá força.";
            case "VINES" -> "Prende inimigos e regenera você.";
            case "TIDAL" -> "Empurra inimigos e te dá graça aquática.";
            default -> "Poder especial.";
        };
    }

    private static List<LivingEntity> near(Player p, double r) {
        List<LivingEntity> l = new ArrayList<>();
        for (Entity e : p.getNearbyEntities(r, r, r)) {
            if (!(e instanceof LivingEntity le) || e instanceof ArmorStand) continue;
            if (e instanceof Player o && (o.getGameMode() == GameMode.CREATIVE || o.getGameMode() == GameMode.SPECTATOR)) continue;
            l.add(le);
        }
        return l;
    }

    private static void snd(Player p, String key, float pitch) {
        p.getWorld().playSound(p.getLocation(), key, 1f, pitch);
    }

    private static void ring(Location c, double radius, Particle part, int points) {
        World w = c.getWorld();
        for (int i = 0; i < points; i++) {
            double a = 2 * Math.PI * i / points;
            w.spawnParticle(part, c.getX() + Math.cos(a) * radius, c.getY() + 0.2, c.getZ() + Math.sin(a) * radius, 1, 0, 0, 0, 0);
        }
    }

    private static void away(Player p, LivingEntity e, double force, double up) {
        Vector v = e.getLocation().toVector().subtract(p.getLocation().toVector());
        if (v.lengthSquared() < 0.0001) v = new Vector(0, 0, 1);
        e.setVelocity(v.normalize().multiply(force).setY(up));
    }

    public static void cast(VoidRaces pl, Player p, Race r) {
        double s = 1 + 0.5 * (r.tier - 1);
        Location l = p.getLocation();
        World w = p.getWorld();
        switch (r.power) {
            case "DASH" -> {
                p.setVelocity(l.getDirection().normalize().multiply(1.6 + 0.2 * s).setY(0.3));
                p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 80, 2));
                w.spawnParticle(Particle.CLOUD, l, 30, 0.4, 0.2, 0.4, 0.05);
                snd(p, "minecraft:entity.ender_dragon.flap", 1.2f);
            }
            case "HEAL" -> {
                double amt = 6 * s;
                List<Player> ps = new ArrayList<>();
                ps.add(p);
                for (Entity e : p.getNearbyEntities(6, 6, 6)) if (e instanceof Player o) ps.add(o);
                for (Player o : ps) {
                    double max = o.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH).getValue();
                    o.setHealth(Math.min(max, o.getHealth() + amt));
                    o.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 100, 1));
                    o.getWorld().spawnParticle(Particle.HEART, o.getLocation().add(0, 1.2, 0), 8, 0.4, 0.4, 0.4, 0);
                }
                ring(l, 4, Particle.END_ROD, 40);
                snd(p, "minecraft:entity.player.levelup", 1.4f);
            }
            case "FIREBALL" -> {
                int n = r.tier + 1;
                new BukkitRunnable() {
                    int i = 0;
                    public void run() {
                        if (i++ >= n || !p.isOnline()) { cancel(); return; }
                        p.launchProjectile(SmallFireball.class, p.getEyeLocation().getDirection().multiply(1.4));
                        snd(p, "minecraft:entity.blaze.shoot", 1f);
                    }
                }.runTaskTimer(pl, 0L, 4L);
            }
            case "FROST" -> {
                for (LivingEntity e : near(p, 6 + s)) {
                    e.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 100, 3));
                    e.setFreezeTicks(220);
                    e.damage(3 * s, p);
                }
                ring(l, 3, Particle.SNOWFLAKE, 40);
                ring(l, 5, Particle.SNOWFLAKE, 60);
                snd(p, "minecraft:block.glass.break", 0.7f);
            }
            case "LIGHTNING" -> {
                Location eye = p.getEyeLocation();
                RayTraceResult rt = w.rayTraceEntities(eye, eye.getDirection(), 25, 1.0, e -> e != p && e instanceof LivingEntity);
                Location target;
                LivingEntity victim = null;
                if (rt != null && rt.getHitEntity() instanceof LivingEntity le) { victim = le; target = le.getLocation(); }
                else {
                    RayTraceResult rb = w.rayTraceBlocks(eye, eye.getDirection(), 25);
                    target = rb != null ? rb.getHitPosition().toLocation(w) : eye.clone().add(eye.getDirection().multiply(15));
                }
                w.strikeLightningEffect(target);
                for (LivingEntity e : target.getNearbyLivingEntities(3)) if (e != p) e.damage(8 * s, p);
                if (victim != null) victim.setFireTicks(60);
            }
            case "SHOCKWAVE" -> {
                for (LivingEntity e : near(p, 5 + s)) { e.damage(4 * s, p); away(p, e, 1.3, 0.55); }
                ring(l, 2, Particle.EXPLOSION, 6);
                ring(l, 4, Particle.CLOUD, 40);
                snd(p, "minecraft:entity.generic.explode", 0.8f);
            }
            case "STEALTH" -> {
                p.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, 120 + 20 * r.tier, 0));
                p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 120 + 20 * r.tier, 2));
                w.spawnParticle(Particle.CLOUD, l.clone().add(0, 1, 0), 40, 0.4, 0.6, 0.4, 0.02);
                snd(p, "minecraft:entity.enderman.teleport", 0.8f);
            }
            case "GUST" -> {
                p.setVelocity(l.getDirection().multiply(0.8).setY(1.2 + 0.3 * s));
                p.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, 200, 0));
                w.spawnParticle(Particle.CLOUD, l, 40, 0.5, 0.1, 0.5, 0.08);
                snd(p, "minecraft:entity.phantom.flap", 1.3f);
            }
            case "TOXIC" -> {
                for (LivingEntity e : near(p, 5 + s)) {
                    e.addPotionEffect(new PotionEffect(PotionEffectType.POISON, (int) (60 * s), 1));
                    e.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, 100, 0));
                }
                w.spawnParticle(Particle.WITCH, l.clone().add(0, 1, 0), 80, 2.5, 0.8, 2.5, 0.02);
                snd(p, "minecraft:entity.witch.drink", 0.8f);
            }
            case "BITE" -> {
                Location eye = p.getEyeLocation();
                RayTraceResult rt = w.rayTraceEntities(eye, eye.getDirection(), 4.5, 1.0, e -> e != p && e instanceof LivingEntity);
                if (rt != null && rt.getHitEntity() instanceof LivingEntity le) {
                    double dmg = 5 * s;
                    le.damage(dmg, p);
                    double max = p.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH).getValue();
                    p.setHealth(Math.min(max, p.getHealth() + dmg / 2));
                    w.spawnParticle(Particle.CRIT, le.getLocation().add(0, 1, 0), 30, 0.3, 0.5, 0.3, 0.2);
                    w.spawnParticle(Particle.HEART, p.getLocation().add(0, 1.5, 0), 5, 0.3, 0.3, 0.3, 0);
                    snd(p, "minecraft:entity.wolf.growl", 0.9f);
                } else p.sendActionBar(VoidRaces.c("&cNenhum alvo à frente."));
            }
            case "ROAR" -> {
                for (LivingEntity e : near(p, 7)) {
                    e.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, 120, 1));
                    e.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 80, 1));
                    away(p, e, 0.8, 0.3);
                }
                p.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 200, 1));
                ring(l, 3, Particle.CLOUD, 30);
                ring(l, 6, Particle.CLOUD, 50);
                snd(p, "minecraft:entity.ender_dragon.growl", 0.9f);
            }
            case "VINES" -> {
                for (LivingEntity e : near(p, 6)) {
                    e.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 70, 5));
                    e.addPotionEffect(new PotionEffect(PotionEffectType.WEAKNESS, 70, 0));
                    w.spawnParticle(Particle.HAPPY_VILLAGER, e.getLocation(), 15, 0.3, 0.8, 0.3, 0);
                }
                p.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 100, 2));
                ring(l, 5, Particle.HAPPY_VILLAGER, 40);
                snd(p, "minecraft:block.grass.break", 0.8f);
            }
            case "TIDAL" -> {
                for (LivingEntity e : near(p, 6)) { e.damage(2 * s, p); away(p, e, 1.4, 0.4); }
                p.addPotionEffect(new PotionEffect(PotionEffectType.DOLPHINS_GRACE, 200, 2));
                p.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 80, 1));
                ring(l, 3, Particle.SPLASH, 50);
                ring(l, 5, Particle.SPLASH, 70);
                snd(p, "minecraft:entity.dolphin.splash", 0.8f);
            }
            default -> {}
        }
    }
}

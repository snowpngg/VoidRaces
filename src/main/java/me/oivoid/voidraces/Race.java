package me.oivoid.voidraces;

import org.bukkit.Material;
import java.util.*;

public class Race {
    public String id, name, color, family, power;
    public Material icon = Material.PAPER;
    public double hearts;
    public int tier, max;
    public List<String> vant = new ArrayList<>(), desv = new ArrayList<>(), passives = new ArrayList<>();

    public String display() { return color + name; }
}

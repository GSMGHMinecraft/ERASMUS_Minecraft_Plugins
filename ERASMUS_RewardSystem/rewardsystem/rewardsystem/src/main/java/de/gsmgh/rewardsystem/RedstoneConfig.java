package de.gsmgh.rewardsystem;

import org.bukkit.Bukkit;
import org.bukkit.Location;

import java.util.ArrayList;
import java.util.List;

//configs for the Hall Of Europe
public class RedstoneConfig {

    // worldname for room, door, stars
    public static final String WORLD = "Escaperooms";

    public static Location getRegionCorner1() {
        return new Location(Bukkit.getWorld(WORLD), -25, -42, 29);
    }
    
    public static Location getRegionCorner2() {
        return new Location(Bukkit.getWorld(WORLD), 11, -60, 50);
    }

    public static Location getTriggerLocation() {
        return new Location(Bukkit.getWorld(WORLD), -7, -59, 29);

    public static Location getDoorTorchLocation() {
        return new Location(Bukkit.getWorld(WORLD), -7, -61, 28);
    }

    
    public static Location getDoorBlockLocation() {
        return new Location(Bukkit.getWorld(WORLD), -7, -59, 28); // <-- anpassen (iron door bottom)
    }

    // list of the stars in the EU-flag
    public static List<Location> getLampTriggerLocations() {
        List<Location> list = new ArrayList<>();
        list.add(new Location(Bukkit.getWorld(WORLD), -7, -45, 50));
        list.add(new Location(Bukkit.getWorld(WORLD), -10, -46, 50));
        list.add(new Location(Bukkit.getWorld(WORLD), -12, -48, 50));
        list.add(new Location(Bukkit.getWorld(WORLD), -13, -51, 50));
        list.add(new Location(Bukkit.getWorld(WORLD), -12, -54, 50));
        list.add(new Location(Bukkit.getWorld(WORLD), -10, -56, 50));
        list.add(new Location(Bukkit.getWorld(WORLD), -7, -57, 50));
        list.add(new Location(Bukkit.getWorld(WORLD), -4, -56, 50));
        list.add(new Location(Bukkit.getWorld(WORLD), -2, -54, 50));
        list.add(new Location(Bukkit.getWorld(WORLD), -1, -51, 50));
        list.add(new Location(Bukkit.getWorld(WORLD), -2, -48, 50));
        list.add(new Location(Bukkit.getWorld(WORLD), -4, -46, 50));
        return list;
    }
}

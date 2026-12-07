package de.gsmgh.rewardsystem;

import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.advancement.Advancement;
import org.bukkit.plugin.java.JavaPlugin;


//register Advancemant for the memories room
public class AdvancementManager {

    private final JavaPlugin plugin;

    private NamespacedKey unlockExampleKey;

    public AdvancementManager(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public void registerAdvancements() {
        unlockExampleKey = new NamespacedKey(plugin, "unlock_memories");

        String json = """
        {
          "display": {
            "icon": { "item": "minecraft:iron_bars" },
            "title": { "text": "Escaped!" },
            "description": { "text": "You unlocked the memories room 🔓" },
            "frame": "task",
            "show_toast": true,
            "announce_to_chat": true,
            "hidden": false
          },
          "criteria": {
            "unlock": {
              "trigger": "minecraft:impossible"
            }
          }
        }
        """;

        try {
            Bukkit.getUnsafe().loadAdvancement(unlockExampleKey, json);
        } catch (IllegalArgumentException ignored) {
            // existiert bereits (z. B. bei Reload)
        }
    }

    public Advancement getUnlockExample() {
        return Bukkit.getAdvancement(unlockExampleKey);
    }

    public NamespacedKey getUnlockExampleKey() {
        return unlockExampleKey;
    }

}
package de.gsmgh.rewardsystem.listeners;


import de.gsmgh.rewardsystem.RewardSystem;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.*;

import static org.bukkit.Bukkit.getLogger;

public class BlockInteractListener implements Listener {

    private final RewardSystem plugin;

    private final Map<UUID, Set<String>> claims = new HashMap<>();

    public final String[] allowedWorlds = {"History", "Geography", "Culture", "Science", "Politics", "Schoolsystems"};

    public BlockInteractListener(RewardSystem plugin) {
        this.plugin = plugin;
        loadClaimsFromConfig();
    }

    //detect right players interactions with blocks
    @EventHandler
    public void onPlayerInteract(PlayerInteractEvent event) {

        //just continue with right click events
        if (!(event.getAction() == Action.RIGHT_CLICK_BLOCK)) {
            return;
        }

        //save the clicked block
        Block clickedBlock = event.getClickedBlock();

        //save the clicked hand
        EquipmentSlot hand = event.getHand();

        if (hand == null) {
            return;
        }

        if (clickedBlock == null) {
            return;
        }

        //just continue when clicked block is an AMETHIST_CLUSTER
        if (!(clickedBlock.getType() == Material.AMETHYST_CLUSTER)) {
            return;
        }

        //just continue with clicks from the EquipmentSlot
        if (hand != EquipmentSlot.HAND) {
            return;
        }

        //save Player data and location data of the clicked block
        Player player = event.getPlayer();
        UUID playerId = player.getUniqueId();
        Location loc = clickedBlock.getLocation();
        String worldname = loc.getWorld().getName();

        //check if the block is in an allowed escape room world
        boolean allowed = false;
        for (String w : allowedWorlds) {
            if (w.equals(worldname)) {
                allowed = true;
                break;
            }
        }
        if (!allowed) {
            return;
        }

        //create block id
        String blockId = loc.getWorld().getName() + ":" + loc.getBlockX() + ":" + loc.getBlockY() + ":" + loc.getBlockZ();

        //check if block is already in the database
        Set<String> playerClaims = claims.computeIfAbsent(playerId, k -> new HashSet<>());

        if (playerClaims.contains(blockId)) {
            player.sendMessage("You have already earned this star.");
            return;
        }

        //store block id to database
        playerClaims.add(blockId);

        saveClaimsToConfigAsync();

        plugin.handleAdd(player, new String[] {String.valueOf(playerClaims.size())});

        player.sendMessage("You now have " + playerClaims.size() + " stars.");
        if (playerClaims.size() >= 12) {
            plugin.giveAdvancement(player);
        }

    }


    //load all claimed stars from database
    private void loadClaimsFromConfig() {
        ConfigurationSection sec = plugin.getConfig().getConfigurationSection("amethyst-claims");
        if (sec == null) return;

        for (String playerUuidStr : sec.getKeys(false)) {
            try {
                UUID playerUuid = UUID.fromString(playerUuidStr);
                List<String> blocks = sec.getStringList(playerUuidStr);
                Set<String> set = new HashSet<>(blocks);
                claims.put(playerUuid, set);
            } catch (IllegalArgumentException e) {
                plugin.getLogger().warning("Ungültige UUID in config amethyst-claims: " + playerUuidStr);
            }
        }
    }

    //save all claims to database
    private void saveClaimsToConfigAsync() {
        // Speicherung auf dem Hauptthread via Scheduler (config isn't thread-safe)
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            // Kopie erzeugen, um Race Conditions zu vermeiden
            Map<String, List<String>> toSave = new HashMap<>();
            synchronized (claims) {
                for (Map.Entry<UUID, Set<String>> e : claims.entrySet()) {
                    toSave.put(e.getKey().toString(), new ArrayList<>(e.getValue()));
                }
            }

            // Dann auf main thread das eigentliche config schreiben
            Bukkit.getScheduler().runTask(plugin, () -> {
                ConfigurationSection sec = plugin.getConfig().createSection("amethyst-claims");
                for (Map.Entry<String, List<String>> e : toSave.entrySet()) {
                    sec.set(e.getKey(), e.getValue());
                }
                plugin.saveConfig();
            });
        });
    }

    // saving method of the claims before server shutdowns
    public void saveAllNow() {
        ConfigurationSection sec = plugin.getConfig().createSection("amethyst-claims");
        for (Map.Entry<UUID, Set<String>> e : claims.entrySet()) {
            sec.set(e.getKey().toString(), new ArrayList<>(e.getValue()));
        }
        plugin.saveConfig();
    }

    //reset stars of a player
    public boolean resetClaims(CommandSender sender) {

        if (!(sender instanceof Player p)) {
            return false;
        }

        UUID id = p.getUniqueId();

        if (!claims.containsKey(id)) {
            return false;
        }

        claims.remove(id);
        saveClaimsToConfigAsync();
        sender.sendMessage("You reset your stars successfully!");
        return  true;
    }

    //show ammount off stars to a player
    public int getStars(UUID playerId) {

        if (!claims.containsKey(playerId)) {
            return 0;
        }

        Set<String> playerClaims = claims.computeIfAbsent(playerId, k -> new HashSet<>());

        return playerClaims.size();

    }

}

package de.gsmgh.rewardsystem;

import de.gsmgh.rewardsystem.listeners.WalkZoneListener;
import org.bukkit.*;
import org.bukkit.advancement.Advancement;
import org.bukkit.advancement.AdvancementProgress;
import org.bukkit.block.Block;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;


import java.awt.geom.AffineTransform;
import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;


import de.gsmgh.rewardsystem.listeners.BlockInteractListener;

public class RewardSystem extends JavaPlugin implements Listener {

    // ----- CONFIG -----
    private static final int STARS_PER_DEGREESTAR = 10; // change this to adjust conversion cost

    private BlockInteractListener blockInteractListener;

    // ----- DATA -----
    private final Map<UUID, Integer> starsMap = new ConcurrentHashMap<>();
    private final Map<UUID, Integer> degreeStarsMap = new ConcurrentHashMap<>();
    private File dataFile;
    private final Object fileLock = new Object();
    private AdvancementManager advancementManager;

    @Override
    public void onEnable() {
        getLogger().info("RewardSystem enabling...");
        blockInteractListener = new BlockInteractListener(this);
        getServer().getPluginManager().registerEvents(blockInteractListener, this);

        WalkZoneListener walkZoneListener = new WalkZoneListener(this);
        getServer().getPluginManager().registerEvents(walkZoneListener, this);

        if (!getDataFolder().exists()) getDataFolder().mkdirs();
        dataFile = new File(getDataFolder(), "players.yml");
        loadData();
        getLogger().info("RewardSystem enabled. Loaded " + starsMap.size() + " players.");

        //BlockInteractListener
        saveDefaultConfig();

        advancementManager = new AdvancementManager(this);
        advancementManager.registerAdvancements();

    }

    @Override
    public void onDisable() {
        saveAllSync();
        getLogger().info("RewardSystem disabled.");

        //BlockInteractListener
        if (blockInteractListener != null) {
            blockInteractListener.saveAllNow();
        }

        boolean b = Bukkit.getUnsafe().removeAdvancement(advancementManager.getUnlockExampleKey());

    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        switch (command.getName().toLowerCase()) {
            case "stars": return handleStars(sender);
            case "resetstars": return blockInteractListener.resetClaims(sender);
            case "tpmemories": return  handleTPMemories();
            default: return false;
        }
    }

    //teleport players who want to enter the memories room without all stars
    private boolean handleTPMemories() {
        
        World world = Bukkit.getWorld("Escaperooms");
        
        Location targetCoordinate = new Location(world, -3, -59, -17).add(0.5, 1, 0.5);
        targetCoordinate.setYaw(90);
        Coordinate corner1 = new Coordinate(-6, -57, -16);
        Coordinate corner2 = new Coordinate(-8, -60, -18);

        int minX = Math.min(corner1.getX(), corner2.getX());
        int minY = Math.min(corner1.getY(), corner2.getY());
        int minZ = Math.min(corner1.getZ(), corner2.getZ());

        int maxX = Math.max(corner1.getX(), corner2.getX());
        int maxY = Math.max(corner1.getY(), corner2.getY());
        int maxZ = Math.max(corner1.getZ(), corner2.getZ());

        for (Player p : Bukkit.getOnlinePlayers()) {

            if (!p.getWorld().equals(world)) {              
                continue;
            }

            Location pLoc = p.getLocation();
            
            if (pLoc.getBlockX() < minX || pLoc.getBlockX() > maxX ||
                pLoc.getBlockY() < minY || pLoc.getBlockY() > maxY ||
                pLoc.getBlockZ() < minZ || pLoc.getBlockZ() > maxZ ) {
                
                continue;
            }
            
            if (blockInteractListener.getStars(p.getUniqueId()) < 12) {
                p.teleport(targetCoordinate);
                p.playSound(p.getLocation(),Sound.ENTITY_GENERIC_EXPLODE, 1.0f, 1.2f);
                p.sendMessage("You have to collect all stars in the escaperooms to enter this room.");
            } else {
                p.playSound(p.getLocation(),Sound.BLOCK_AMETHYST_BLOCK_PLACE, 1.0f, 1.2f);
            }
            
        }

        return true;

    }

    // ----- COMMANDS -----
    private boolean handleStars(CommandSender sender) {
        if (!(sender instanceof Player)) {
            sender.sendMessage("Players only.");
            return true;
        }
        Player p = (Player) sender;
        int stars = blockInteractListener.getStars(p.getUniqueId());
        int deg = getDegreeStars(p.getUniqueId());

        p.sendMessage(ChatColor.YELLOW + "Stars: " + ChatColor.GOLD + stars);
        p.sendMessage(buildStarLine(stars));
        return true;
    }

    public boolean handleAdd(CommandSender sender, String[] args) {
        if (args.length == 0) {
            sender.sendMessage(ChatColor.RED + "Usage: /addstars <player> <amount>");
            return false;
        }

        if (args.length == 1 && sender instanceof Player) {
            try {
                int amount = Integer.parseInt(args[0]);
                Player p = (Player) sender;
                addStarsAsync(p.getUniqueId(), amount);
                p.sendMessage(ChatColor.GREEN + "You received 1 Star!");
            } catch (NumberFormatException e) {
                sender.sendMessage(ChatColor.RED + "Invalid number.");
            }
            return true;
        }

        if (args.length == 2) {
            String targetName = args[0];
            int amount;
            try {
                amount = Integer.parseInt(args[1]);
            } catch (NumberFormatException e) {
                sender.sendMessage(ChatColor.RED + "Invalid number.");
                return true;
            }

            Player target = Bukkit.getPlayerExact(targetName);
            if (target != null) {
                addStarsAsync(target.getUniqueId(), amount);
                sender.sendMessage(ChatColor.GREEN + "Added " + amount + " Stars to " + target.getName());
            } else {
                sender.sendMessage(ChatColor.RED + "Player not found.");
            }
            return true;
        }

        sender.sendMessage(ChatColor.RED + "Usage: /" + "addstars" + " <player> <amount>");
        return true;
    }

    // ----- DATA ACCESS -----
    public int getStars(UUID id) { return blockInteractListener.getStars(id); }
    private int getDegreeStars(UUID id) { return degreeStarsMap.getOrDefault(id, 0); }

    public void addStarsAsync(UUID id, int amount) {
        starsMap.put(id, amount);
        savePlayerAsync(id);
    }

    // ----- VISUAL -----
    private String buildStarLine(int stars) {
        if (stars <= 0) return ChatColor.GRAY + "(No Stars)";
        int limit = Math.min(50, stars);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < limit; i++) sb.append(ChatColor.GOLD).append("⭐");
        if (stars > limit) sb.append(ChatColor.GRAY).append(" (+" + (stars - limit) + ")");
        return sb.toString();
    }

    private String buildDegreeStarLine(int deg) {
        if (deg <= 0) return ChatColor.GRAY + "(No DegreeStars)";
        int limit = Math.min(25, deg);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < limit; i++) sb.append(ChatColor.LIGHT_PURPLE).append("✶");
        if (deg > limit) sb.append(ChatColor.GRAY).append(" (+" + (deg - limit) + ")");
        return sb.toString();
    }

    // ----- FILE HANDLING -----
    private void loadData() {
        synchronized (fileLock) {
            try {
                if (!dataFile.exists()) dataFile.createNewFile();
                FileConfiguration cfg = YamlConfiguration.loadConfiguration(dataFile);
                if (cfg.getConfigurationSection("players") != null) {
                    for (String key : cfg.getConfigurationSection("players").getKeys(false)) {
                        try {
                            UUID id = UUID.fromString(key);
                            starsMap.put(id, cfg.getInt("players." + key + ".stars", 0));
                            degreeStarsMap.put(id, cfg.getInt("players." + key + ".degreestars", 0));
                        } catch (IllegalArgumentException ignored) {}
                    }
                }
            } catch (IOException e) {
                getLogger().severe("Could not load data: " + e.getMessage());
            }
        }
    }

    //save stars
    private void savePlayerAsync(UUID id) {
        Bukkit.getScheduler().runTaskAsynchronously(this, () -> {
            synchronized (fileLock) {
                try {
                    FileConfiguration cfg = YamlConfiguration.loadConfiguration(dataFile);
                    cfg.set("players." + id + ".stars", starsMap.getOrDefault(id, 0));
                    cfg.save(dataFile);
                } catch (IOException e) {
                    getLogger().severe("Save error: " + e.getMessage());
                }
            }
        });
    }

    private void saveAllSync() {
        synchronized (fileLock) {
            try {
                FileConfiguration cfg = new YamlConfiguration();
                for (UUID id : starsMap.keySet()) {
                    cfg.set("players." + id + ".stars", starsMap.get(id));
                    cfg.set("players." + id + ".degreestars", degreeStarsMap.getOrDefault(id, 0));
                }
                cfg.save(dataFile);
            } catch (IOException e) {
                getLogger().severe("Save error: " + e.getMessage());
            }
        }
    }

    public void onPlayerInteract(PlayerInteractEvent event) {
        Player player = event.getPlayer();

        // checks if a block was clicked
        if (event.getAction() == Action.RIGHT_CLICK_BLOCK) {
            Block clickedBlock = event.getClickedBlock();
            if (clickedBlock == null) return;
            addStarsAsync(player.getUniqueId(), 1);

            // check if the block was an AMETHIST_CLUSTER
            if (clickedBlock.getType() == Material.AMETHYST_CLUSTER) {
                player.sendMessage(ChatColor.LIGHT_PURPLE + "Du hast einen Amethystkristall angeklickt!");
                addStarsAsync(player.getUniqueId(), 1);

                player.sendMessage("Du hast einen Stern erhalten!");

            }
        }
    }

    //initialize AdvancementManager
    public AdvancementManager getAdvancementManager() {
        return advancementManager;
    }

    //give the advangement to a player
    public void giveAdvancement(Player p) {
        Advancement adv  = this.getAdvancementManager().getUnlockExample();

        if (adv == null) {
            p.sendMessage("§CAdvancement nicht geladen.");
            return;
        }

        AdvancementProgress progress = p.getAdvancementProgress(adv);

        if (progress.isDone()) {
            return;
        }

        for (String criteria : progress.getRemainingCriteria()) {
            progress.awardCriteria(criteria);
        }
    }

}
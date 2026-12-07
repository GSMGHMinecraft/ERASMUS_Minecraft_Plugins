package de.gsmgh.rewardsystem.listeners;

import de.gsmgh.rewardsystem.Coordinate;
import de.gsmgh.rewardsystem.RedstoneConfig;
import de.gsmgh.rewardsystem.RewardSystem;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.data.Openable;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Firework;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.inventory.meta.FireworkMeta;

import java.util.*;

/**
 * WalkZoneListener: Region-basiert (AABB)
 * - Betritt ein Spieler die Region -> handleEnterZone
 * - Verläßt er die Region -> handleLeaveZone
 */
public class WalkZoneListener implements Listener {

    private final RewardSystem plugin;
    private final Set<UUID> playersInZone = Collections.synchronizedSet(new HashSet<>());
    private final Map<UUID, List<Location>> placedBlocksByPlayer = Collections.synchronizedMap(new HashMap<>());

    private final Location corner1;
    private final Location corner2;
    private final Location doorTorchLoc;
    private final Location doorBlockLoc;
    private final List<Location> lampLocations;

    // Normalisierte min/max Koordinaten für die AABB
    private final int minX, minY, minZ, maxX, maxY, maxZ;
    private final String worldName;

    public WalkZoneListener(RewardSystem plugin) {
        this.plugin = plugin;
        this.corner1 = RedstoneConfig.getRegionCorner1();
        this.corner2 = RedstoneConfig.getRegionCorner2();
        this.doorTorchLoc = RedstoneConfig.getDoorTorchLocation();
        this.doorBlockLoc = RedstoneConfig.getDoorBlockLocation();
        this.lampLocations = RedstoneConfig.getLampTriggerLocations();

        plugin.getLogger().info(ChatColor.LIGHT_PURPLE + "WalkZoneListener started");

        this.worldName = "Escaperooms";

        // calculate the borders of the Hall Of Europe
        if (corner1 != null && corner2 != null) {
            int x1 = corner1.getBlockX();
            int y1 = corner1.getBlockY();
            int z1 = corner1.getBlockZ();
            int x2 = corner2.getBlockX();
            int y2 = corner2.getBlockY();
            int z2 = corner2.getBlockZ();

            this.minX = Math.min(x1, x2);
            this.minY = Math.min(y1, y2);
            this.minZ = Math.min(z1, z2);
            this.maxX = Math.max(x1, x2);
            this.maxY = Math.max(y1, y2);
            this.maxZ = Math.max(z1, z2);
        } else {
            // Fallback: leere Region
            minX = minY = minZ = maxX = maxY = maxZ = 0;
            plugin.getLogger().warning(ChatColor.RED + "WalkZoneListener: Region corners not set!");
        }

    }

    //detect player movements
    @EventHandler
    public void onPlayerMove(PlayerMoveEvent event) {
        if (event.getTo() == null) return;

        //return, when the player didn't change the block
        if (event.getFrom().getBlockX() == event.getTo().getBlockX()
                && event.getFrom().getBlockY() == event.getTo().getBlockY()
                && event.getFrom().getBlockZ() == event.getTo().getBlockZ()) {
            return;
        }

        Player player = event.getPlayer();
        UUID id = player.getUniqueId();

        boolean wasInside = isInsideRegion(event.getFrom());
        boolean isInside = isInsideRegion(event.getTo());

        //check if the player entered or left the region
        if (!wasInside && isInside) {
            // Enter region
            if (!playersInZone.contains(id)) {
                playersInZone.add(id);
                handleEnterZone(player);
            }
        } else if (wasInside && !isInside) {
            // Leave region
            if (playersInZone.contains(id)) {
                playersInZone.remove(id);
                handleLeaveZone(player);
            }
        }
        
    }

    //detect player teleports
    @EventHandler
    public void onPlayerTeleport(PlayerTeleportEvent event) {
        if (event.getTo() == null) return;
        Player p = event.getPlayer();
        UUID id = p.getUniqueId();

        boolean wasInside = playersInZone.contains(id);
        boolean willBeInside = isInsideRegion(event.getTo());

        if (wasInside && !willBeInside) {
            playersInZone.remove(id);
            handleLeaveZone(p);
        } else if (!wasInside && willBeInside) {
            playersInZone.add(id);
            handleEnterZone(p);
        }
    }

    //detect players who disconnect from server
    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        Player p = event.getPlayer();
        UUID id = p.getUniqueId();
        if (playersInZone.contains(id)) {
            playersInZone.remove(id);
            handleLeaveZone(p);
        }
    }

    // checks if the location is inside the Hall Of Europe
    private boolean isInsideRegion(Location loc) {
        UUID playerId = null;
        if (loc != null && loc.getWorld() != null) {
            playerId = loc.getWorld().getPlayers().stream()
                    .filter(p -> p.getLocation().equals(loc))
                    .map(Player::getUniqueId)
                    .findFirst().orElse(null);
        }

        if (loc == null) {
            Bukkit.getLogger().info(ChatColor.RED + "[DEBUG] Location is null -> returning false");
            return false;
        }
        if (loc.getWorld() == null) {
            Bukkit.getLogger().info(ChatColor.RED + "[DEBUG] Location world is null -> returning false");
            return false;
        }
        if (worldName == null) {
            Bukkit.getLogger().info(ChatColor.RED + "[DEBUG] worldName in listener is null -> returning false");
            return false;
        }

        String locWorld = loc.getWorld().getName();

        if (!locWorld.equals(worldName)) {
            return false;
        }

        int x = loc.getBlockX();
        int y = loc.getBlockY();
        int z = loc.getBlockZ();

        boolean insideX = x >= minX && x <= maxX;
        boolean insideY = y >= minY && y <= maxY;
        boolean insideZ = z >= minZ && z <= maxZ;

        boolean inside = insideX && insideY && insideZ;

        return inside;
    }

    //Sets the stars of the EU-flag for the entering player
    private void handleEnterZone(Player player) {
        UUID id = player.getUniqueId();

        // enable the lights for the ammount of stars
        int stars = plugin.getStars(id);
        if (stars < 0) return;

        int toPlace = Math.min(stars, lampLocations.size());
        List<Location> placed = Collections.synchronizedList(new ArrayList<>());
        World escaperooms = Bukkit.getWorld("Escaperooms");


        //Coordinates of the lights in the EU-flag
        Coordinate[] coords = new Coordinate[13];

        coords[0] = new Coordinate(0,0,0);
        coords[1] = new Coordinate(-7, -45, 50);
        coords[2] = new Coordinate(-10, -46, 50);
        coords[3] = new Coordinate(-12, -48, 50);
        coords[4] = new Coordinate(-13, -51, 50);
        coords[5] = new Coordinate(-12, -54, 50);
        coords[6] = new Coordinate(-10, -56, 50);
        coords[7] = new Coordinate(-7, -57, 50);
        coords[8] = new Coordinate(-4, -56, 50);
        coords[9] = new Coordinate(-2, -54, 50);
        coords[10] = new Coordinate(-1, -51, 50);
        coords[11] = new Coordinate(-2, -48, 50);
        coords[12] = new Coordinate(-4, -46, 50);

        if (escaperooms == null) return;

        escaperooms.getBlockAt(-7, -61, 28).setType(Material.QUARTZ_BLOCK);     //close door

        //enable the correct ammount of stars
        for (int i = 1; i <= 12; i++) {
            Coordinate c = coords[i];

            int x = c.getX();
            int y = c.getY();
            int z = c.getZ();

            if(i <= stars) {
                escaperooms.getBlockAt(x, y, z).setType(Material.REDSTONE_BLOCK);
            } else {
                escaperooms.getBlockAt(x, y, z).setType(Material.QUARTZ_BLOCK);
            }


        }

        //congratulate to players who earned all stars
        if (stars >= 12) {


            Location loc1 = new Location(escaperooms, -2, -59, 41).add(0.5, 1, 0.5);
            Location loc2 = new Location(escaperooms, -12, -59, 41).add(0.5, 1, 0.5);

            Firework firework1 = (Firework) loc1.getWorld().spawnEntity(loc1, EntityType.FIREWORK);
            FireworkMeta meta = firework1.getFireworkMeta();

            meta.addEffect(FireworkEffect.builder()
                    .withColor(Color.RED, Color.BLUE, Color.GREEN, Color.YELLOW, Color.PURPLE)
                    .with(FireworkEffect.Type.BALL_LARGE)
                    .flicker(true)
                    .trail(true)
                    .build());
            meta.setPower(1);
            firework1.setFireworkMeta(meta);

            Firework firework2 = (Firework) loc2.getWorld().spawnEntity(loc2, EntityType.FIREWORK);
            firework2.setFireworkMeta(meta.clone());

            player.sendMessage(ChatColor.GOLD + "Congragulations! You received all stars ⭐⭐⭐⭐⭐⭐⭐⭐⭐⭐⭐⭐");
            player.sendMessage(ChatColor.GOLD + "You unlocked the memories room!");
            player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.2f);
        }

    }

    private void handleLeaveZone(Player player) {
        UUID id = player.getUniqueId();
        World escaperooms = Bukkit.getWorld("Escaperooms");

        if (escaperooms == null) return;

        //List<Location> placed = placedBlocksByPlayer.remove(id);
        //if (placed == null || placed.isEmpty()) return;

        //for (Location loc : placed) {
            //runSync(() -> {
                //Block b = loc.getBlock();
                //if (b.getType() == Material.REDSTONE_BLOCK) b.setType(Material.AIR);
            //});
        //}

        Coordinate[] coords = new Coordinate[13];

        coords[0] = new Coordinate(0,0,0);
        coords[1] = new Coordinate(-7, -45, 50);
        coords[2] = new Coordinate(-10, -46, 50);
        coords[3] = new Coordinate(-12, -48, 50);
        coords[4] = new Coordinate(-13, -51, 50);
        coords[5] = new Coordinate(-12, -54, 50);
        coords[6] = new Coordinate(-10, -56, 50);
        coords[7] = new Coordinate(-7, -57, 50);
        coords[8] = new Coordinate(-4, -56, 50);
        coords[9] = new Coordinate(-2, -54, 50);
        coords[10] = new Coordinate(-1, -51, 50);
        coords[11] = new Coordinate(-2, -48, 50);
        coords[12] = new Coordinate(-4, -46, 50);

        escaperooms.getBlockAt(-7, -61, 28).setType(Material.REDSTONE_TORCH);

        for (int i = 1; i <= 13; i++) {
            Coordinate c = coords[i];
            int x = c.getX();
            int y = c.getY();
            int z = c.getZ();

            escaperooms.getBlockAt(x, y, z).setType(Material.QUARTZ_BLOCK);

        }

    }

}

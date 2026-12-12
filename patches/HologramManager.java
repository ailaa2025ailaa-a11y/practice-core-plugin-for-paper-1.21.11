package com.practicecore.ui;

import com.practicecore.PracticeCore;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.TextDisplay;
import org.bukkit.persistence.PersistentDataType;

import java.util.List;
import java.util.Map;
import java.util.UUID;

public class HologramManager {
    private final PracticeCore plugin;
    private final NamespacedKey holoKey;
    private TextDisplay display;

    public HologramManager(PracticeCore plugin) {
        this.plugin = plugin;
        this.holoKey = new NamespacedKey(plugin, "elo_leaderboard_holo");
        Bukkit.getScheduler().runTaskLater(plugin, this::update, 40L);
        Bukkit.getScheduler().runTaskTimer(plugin, this::update, 600L, 600L);
    }

    public Location getHologramLocation() {
        String s = plugin.getConfig().getString("leaderboard-location");
        if (s != null && !s.isEmpty()) {
            String[] p = s.split(",");
            if (p.length >= 4 && Bukkit.getWorld(p[0]) != null) {
                return new Location(Bukkit.getWorld(p[0]),
                        Double.parseDouble(p[1]), Double.parseDouble(p[2]), Double.parseDouble(p[3]));
            }
        }
        Location lobby = plugin.getArenaManager().getLobbyLocation();
        if (lobby == null) return null;
        return lobby.clone().add(lobby.getDirection().setY(0).normalize().multiply(5)).add(0, 2.6, 0);
    }

    public void setHologramLocation(Location loc) {
        String val = loc.getWorld().getName() + "," + String.format(java.util.Locale.US, "%.2f,%.2f,%.2f", loc.getX(), loc.getY(), loc.getZ());
        plugin.getConfig().set("leaderboard-location", val);
        plugin.saveConfig();
        remove();
        update();
    }

    public void update() {
        Location loc = getHologramLocation();
        if (loc == null || loc.getWorld() == null) return;
        if (!loc.getWorld().isChunkLoaded(loc.getBlockX() >> 4, loc.getBlockZ() >> 4)) return;

        if (display == null || display.isDead() || !display.isValid()) {
            for (Entity e : loc.getWorld().getNearbyEntities(loc, 3, 4, 3)) {
                if (e instanceof TextDisplay td && td.getPersistentDataContainer().has(holoKey, PersistentDataType.BYTE)) {
                    td.remove();
                }
            }
            display = loc.getWorld().spawn(loc, TextDisplay.class, td -> {
                td.setBillboard(Display.Billboard.CENTER);
                td.setShadowed(true);
                td.setSeeThrough(false);
                td.setBackgroundColor(Color.fromARGB(165, 10, 14, 24));
                td.getPersistentDataContainer().set(holoKey, PersistentDataType.BYTE, (byte) 1);
            });
        }

        StringBuilder sb = new StringBuilder();
        sb.append("&b&lTOP 10 ELO LEADERBOARD\n&8&m------------------------\n");
        List<Map.Entry<UUID, Integer>> top = plugin.getStatsManager().getTopElo(10);
        if (top.isEmpty()) {
            sb.append("&7No ranked matches played yet!\n");
        } else {
            int rank = 1;
            for (var entry : top) {
                UUID u = entry.getKey();
                String name = plugin.getStatsManager().getName(u);
                int elo = entry.getValue();
                int wins = plugin.getStatsManager().getWins(u);
                String col = rank == 1 ? "&6&l" : (rank == 2 ? "&f&l" : (rank == 3 ? "&c&l" : "&7"));
                sb.append(col).append("#").append(rank).append(" &e").append(name)
                  .append(" &8- &b").append(elo).append(" ELO &7(").append(wins).append("W)\n");
                rank++;
            }
        }
        sb.append("&8&m------------------------");
        display.text(PracticeCore.cc(sb.toString()));
    }

    public void remove() {
        if (display != null && !display.isDead()) {
            display.remove();
        }
        display = null;
    }
}

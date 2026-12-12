package com.practicecore.ui;

import com.practicecore.PracticeCore;
import com.practicecore.duel.DuelMatch;
import com.practicecore.stats.StatsManager;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class PracticeScoreboardManager {
    private final PracticeCore plugin;
    private final Map<UUID, List<String>> lastLines = new HashMap<>();
    private final Map<UUID, String> lastTab = new HashMap<>();

    public PracticeScoreboardManager(PracticeCore plugin) {
        this.plugin = plugin;
    }

    public void clearCache(Player p) {
        lastLines.remove(p.getUniqueId());
        lastTab.remove(p.getUniqueId());
    }

    public void update(Player p) {
        ScoreboardManager sm = Bukkit.getScoreboardManager();
        if (sm == null) return;
        UUID u = p.getUniqueId();
        StatsManager stats = plugin.getStatsManager();
        if (!stats.isScoreboardEnabled(u)) {
            if (!lastLines.getOrDefault(u, List.of()).isEmpty() || !lastLines.containsKey(u)) {
                lastLines.put(u, List.of());
                p.setScoreboard(sm.getNewScoreboard());
            }
            return;
        }

        List<String> template;
        if (plugin.getDuelManager().isInMatch(p)) {
            DuelMatch m = plugin.getDuelManager().getMatch(p);
            if (m == null) {
                template = plugin.getConfig().getStringList("scoreboard.lobby-lines");
            } else {
                template = m.getKit().boxing
                        ? plugin.getConfig().getStringList("scoreboard.boxing-lines")
                        : plugin.getConfig().getStringList("scoreboard.match-lines");
            }
        } else if (plugin.getPartyManager().isInMatch(p)) {
            template = plugin.getConfig().getStringList("scoreboard.party-match-lines");
        } else if (plugin.getFfaManager().isInFFA(p)) {
            template = plugin.getConfig().getStringList("scoreboard.ffa-lines");
        } else if (plugin.getDuelManager().getQueueName(p) != null) {
            template = plugin.getConfig().getStringList("scoreboard.queue-lines");
        } else {
            template = plugin.getConfig().getStringList("scoreboard.lobby-lines");
        }

        List<String> rendered = new ArrayList<>(template.size());
        for (String raw : template) {
            String line = applyPlaceholders(raw, p, stats, u).replace("&", "§");
            while (rendered.contains(line)) line += " ";
            rendered.add(line);
        }

        if (rendered.equals(lastLines.get(u))) return;
        lastLines.put(u, rendered);

        Scoreboard sb = sm.getNewScoreboard();
        String title = plugin.getConfig().getString("scoreboard.title", "&b&lPRACTICE &f&lPVP");
        Objective obj = sb.registerNewObjective("practice", Criteria.DUMMY, PracticeCore.cc(title));
        obj.setDisplaySlot(DisplaySlot.SIDEBAR);

        int score = rendered.size();
        for (String line : rendered) obj.getScore(line).setScore(score--);
        p.setScoreboard(sb);
    }

    private String applyPlaceholders(String line, Player p, StatsManager stats, UUID u) {
        String rankTag = stats.getEloRank(stats.getElo(u));
        String adminTag = p.hasPermission("practice.admin")
                ? plugin.getConfig().getString("ranks.admin-prefix", "&4&l[Owner] ") : "";
        String fullTab = adminTag + rankTag + " &f" + p.getName();
        if (!fullTab.equals(lastTab.get(u))) {
            lastTab.put(u, fullTab);
            p.playerListName(PracticeCore.cc(fullTab));
        }

        line = line.replace("%player%", p.getName())
                .replace("%rank%", rankTag)
                .replace("%online%", String.valueOf(Bukkit.getOnlinePlayers().size()))
                .replace("%in_queue%", String.valueOf(plugin.getDuelManager().getTotalInQueue()))
                .replace("%in_fight%", String.valueOf(plugin.getDuelManager().getTotalInFight()))
                .replace("%elo%", String.valueOf(stats.getElo(u)))
                .replace("%wins%", String.valueOf(stats.getWins(u)))
                .replace("%losses%", String.valueOf(stats.getLosses(u)))
                .replace("%wlr%", stats.getWLR(u))
                .replace("%kills%", String.valueOf(stats.getKills(u)))
                .replace("%deaths%", String.valueOf(stats.getDeaths(u)))
                .replace("%streak%", String.valueOf(stats.getStreak(u)))
                .replace("%best_streak%", String.valueOf(stats.getBestStreak(u)))
                .replace("%ping%", String.valueOf(p.getPing()))
                .replace("%ffa_players%", String.valueOf(plugin.getFfaManager().getCount()))
                .replace("%ffa_streak%", String.valueOf(plugin.getFfaManager().getStreak(p)));

        String q = plugin.getDuelManager().getQueueName(p);
        line = line.replace("%queue%", q != null ? q : "None");

        com.practicecore.party.PartyMatch pm = plugin.getPartyManager().getMatch(p);
        if (pm != null) {
            line = line.replace("%party_mode%", pm.getMode().name())
                    .replace("%kit%", pm.getKit().id)
                    .replace("%alive%", String.valueOf(pm.getAlive().size()));
        }

        DuelMatch m = plugin.getDuelManager().getMatch(p);
        if (m != null) {
            UUID oppId = m.getOpponent(u);
            Player opp = Bukkit.getPlayer(oppId);
            line = line.replace("%kit%", m.getKit().id)
                    .replace("%opponent%", stats.getName(oppId))
                    .replace("%opp_ping%", opp != null ? String.valueOf(opp.getPing()) : "0")
                    .replace("%duration%", String.valueOf(m.getDurationSeconds()))
                    .replace("%your_rounds%", String.valueOf(m.getRounds(u)))
                    .replace("%opp_rounds%", String.valueOf(m.getRounds(oppId)))
                    .replace("%rounds_needed%", String.valueOf(m.getRoundsNeeded()))
                    .replace("%your_hits%", String.valueOf(m.getHits(u)))
                    .replace("%opp_hits%", String.valueOf(m.getHits(oppId)));
        }
        return line;
    }
}

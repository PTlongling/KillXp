package com.hyt.andan.KillXp;

import io.github.bedwarsrel.BedwarsRel;
import io.github.bedwarsrel.events.BedwarsGameOverEvent;
import io.github.bedwarsrel.events.BedwarsGameStartEvent;
import io.github.bedwarsrel.events.BedwarsPlayerJoinedEvent;
import io.github.bedwarsrel.events.BedwarsPlayerLeaveEvent;
import io.github.bedwarsrel.game.Game;
import ldcr.BedwarsXP.api.XPManager;
import ldcr.BedwarsXP.utils.SoundMachine;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public class KillXp extends JavaPlugin implements Listener {

    // 用 UUID 而非 Player 引用，避免持久化失效的对象
    private final Set<UUID> notifyEnabled = new HashSet<>();

    // 缓存配置，避免每次事件都读 YAML
    private int bili;
    private int golbal;
    private boolean giveKillerXP;
    private String bwPrefix;

    @Override
    public void onEnable() {
        loadConfig();
        Bukkit.getPluginManager().registerEvents(this, this);
        Bukkit.getPluginCommand("killxpreload").setExecutor(this);
        Bukkit.getPluginCommand("kp").setExecutor(this);
        getServer().getConsoleSender().sendMessage("§b§l[KillXp] §a§l插件加载成功!");
    }

    @Override
    public void onDisable() {
        notifyEnabled.clear();
    }

    private void loadConfig() {
        if (!getDataFolder().exists() || !new java.io.File(getDataFolder(), "config.yml").exists()) {
            getServer().getConsoleSender().sendMessage("§b§l[KillXp] §c§l未检测到 config.yml，正在创建默认配置!");
            saveDefaultConfig();
        } else {
            getServer().getConsoleSender().sendMessage("§b§l[KillXp] §a§l检测到 config.yml，开始加载配置!");
        }
        reloadConfig();
        bili         = getConfig().getInt("bili", 50);
        golbal       = getConfig().getInt("golbal", 2000);
        giveKillerXP = getConfig().getBoolean("giveKillerXP", false);
        bwPrefix     = BedwarsRel.getInstance().getConfig().getString("chat-prefix", "&b起床战争")
                           .replace("&", "§");
    }

    // ── 游戏生命周期 ────────────────────────────────────────────

    @EventHandler
    public void onPlayerJoin(BedwarsPlayerJoinedEvent e) {
        // 加入游戏默认开启提示
        notifyEnabled.add(e.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onPlayerLeave(BedwarsPlayerLeaveEvent e) {
        notifyEnabled.remove(e.getPlayer().getUniqueId());
    }

    @EventHandler
    public void onGameStart(BedwarsGameStartEvent e) {
        Game game = e.getGame();
        // 延迟 2 秒发送，等待游戏界面加载完
        Bukkit.getScheduler().runTaskLater(this, () -> {
            for (Player p : game.getPlayers()) {
                p.sendMessage(bwPrefix + " §a§l掠夺经验提示已自动开启，§e/kp§a 可以关闭或开启此功能!");
            }
        }, 40L);
    }

    @EventHandler
    public void onGameOver(BedwarsGameOverEvent e) {
        for (Player p : e.getGame().getPlayers()) {
            notifyEnabled.remove(p.getUniqueId());
        }
    }

    // ── 核心击杀逻辑 ────────────────────────────────────────────

    @EventHandler
    public void onDeath(PlayerDeathEvent e) {
        Player victim = e.getEntity();
        Game bw = BedwarsRel.getInstance().getGameManager().getGameOfPlayer(victim);
        if (bw == null) return;

        Player killer = victim.getKiller();
        if (killer == null) return;

        XPManager xpman = XPManager.getXPManager(bw.getName());
        int stolen = xpman.getXP(victim) * bili / 100;

        if (giveKillerXP) {
            xpman.setXP(killer, xpman.getXP(killer) + stolen);
        }

        // 达到阈值向全游戏玩家广播
        if (stolen >= golbal) {
            String broadcast = bwPrefix + " §e" + killer.getName()
                    + "§f 击杀 §e" + victim.getName()
                    + "§f 并无情地掠夺了 §b" + stolen + "§f 经验!!";
            for (Player p : bw.getPlayers()) {
                p.sendMessage(broadcast);
            }
        }

        // 音效始终播放
        killer.playSound(killer.getLocation(),
                SoundMachine.get("ORB_PICKUP", "ENTITY_EXPERIENCE_ORB_PICKUP"),
                10.0F, 1.0F);

        // Title 仅对开启提示且确实有经验的击杀者显示
        if (stolen > 0 && notifyEnabled.contains(killer.getUniqueId())) {
            TitleAPI.sendTitle(killer, 0, 20, 10, "", "§b+" + stolen + " §a经验");
        }
    }

    // ── 命令处理 ────────────────────────────────────────────────

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        switch (label.toLowerCase()) {
            case "killxpreload":
                if (!sender.hasPermission("killxp.reload") && !sender.isOp()) {
                    sender.sendMessage("§c你没有权限执行此命令!");
                    return true;
                }
                loadConfig();
                sender.sendMessage("§b§l[KillXp] §a配置重载成功!");
                return true;

            case "kp":
                if (!(sender instanceof Player)) {
                    sender.sendMessage("§c只有玩家才能使用此命令!");
                    return true;
                }
                Player player = (Player) sender;
                UUID uid = player.getUniqueId();
                boolean wasEnabled = notifyEnabled.remove(uid);
                if (!wasEnabled) notifyEnabled.add(uid);
                player.sendMessage(bwPrefix + " §a" + (wasEnabled ? "已关闭" : "已开启")
                        + " 击杀经验 Title 提示，再次输入 §e/kp§a 可"
                        + (wasEnabled ? "开启" : "关闭") + "。");
                return true;

            default:
                return false;
        }
    }
}

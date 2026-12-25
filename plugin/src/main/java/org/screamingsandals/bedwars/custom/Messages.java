package org.screamingsandals.bedwars.custom;

/**
 * All player-visible Chinese text for the companion plugin.
 */
public final class Messages {

    private Messages() {
    }

    public static final String JOIN_DENIED = "§c请点击大厅的匹配 NPC 或使用 /bwqueue 加入匹配。";
    public static final String TEAM_DENIED = "§c队伍由匹配系统自动分配。";

    public static final String JOIN_QUEUE = "§a你已加入匹配队列（当前 §e%n% §a人）。";
    public static final String LEAVE_QUEUE = "§e你已离开匹配队列。";
    public static final String NOT_IN_QUEUE = "§e你当前不在匹配队列中。";
    public static final String CANNOT_JOIN_IN_GAME = "§c你正在对局中，无法加入匹配队列。";

    public static final String COUNTDOWN_START = "§e已凑齐 §f%n% §e人，§f%s% §e秒后开始游戏！";
    public static final String COUNTDOWN_CANCELLED = "§c人数不足，匹配已取消。";

    public static final String MATCH_START_FAILED_OFFLINE = "§c匹配启动失败：有玩家离线，其余玩家保留在队列中。";
    public static final String MATCH_START_FAILED_IN_GAME = "§c匹配启动失败：%player% 已在其他对局中，玩家保留在队列中。";
    public static final String MATCH_START_FAILED_CONFIG = "§c竞技场 %map% 配置错误，匹配启动失败。";
    public static final String MATCH_START_FAILED_RETURN_QUEUE = "§c竞技场 %map% 匹配启动失败，玩家已返回队列。";
    public static final String MATCH_START_FAILED_TEAMS = "§c竞技场 %map% 分配队伍失败，玩家已返回队列。";
    public static final String MATCH_START_ANNOUNCE = "§e地图 §f%map% §7| §e模式 §f%mode% §7| §c红队: %red% §7| §9蓝队: %blue%";
    public static final String MATCH_MODE = "%size%v%size%";

    public static final String MATCH_ABORTED = "§c地图 %map% 的对局已取消：%player% 在等待阶段离开，其余玩家已重新加入队列。";
    public static final String MATCH_ABORTED_NO_LEAVER = "§c地图 %map% 的对局已取消，其余玩家已重新加入队列。";

    public static final String MATCH_END_WINNER = "§a%winner% §e在 §f%map% §e获胜！";
    public static final String MATCH_END_NO_WINNER = "§e地图 §f%map% §e对局结束，本局无胜者。";
    public static final String AFK_WARNING = "§c你已超过 1 分钟未活动，5 秒后将移出当前对局！";
    public static final String AFK_KICKED = "§c你因长时间未活动已被移出对局。";

    public static final String COMMAND_USAGE = "§b[起床战争] §f用法：/bwqueue [leave|stats [玩家]|top|force]";
    public static final String ONLY_PLAYERS_LEAVE = "§b[起床战争] §c只有玩家可以使用 /bwqueue leave。";
    public static final String STATS_CONSOLE_USAGE = "§b[起床战争] §f控制台用法：/bwqueue stats <玩家>";
    public static final String STATS_NOT_FOUND = "§b[起床战争] §c未找到玩家 '%player%' 的排位数据。";
    public static final String STATS_LINE = "§b[起床战争] §f%name% §7的排位统计：排位分 §b%rating%§7，等级 %level%§7，胜场 §a%wins%§7，击杀 §a%kills%§7，最终击杀 §a%final_kills%§7，破床 §a%bed_breaks%§7。";
    public static final String TOP_EMPTY = "§b[起床战争] §7暂无排位记录。";
    public static final String TOP_HEADER = "§b[起床战争] §e排位排行榜（前 %count% 名）：";
    public static final String TOP_LINE = "§b#%rank% §f%name% §7- §b%rating%分 §7等级:%level% §7(胜:%wins% 击杀:%kills% 终杀:%final_kills% 破床:%bed_breaks%)";
    public static final String TOP_UNKNOWN_NAME = "未知玩家";

    public static final String FORCE_NO_PERMISSION = "§b[起床战争] §c你没有权限使用 /bwqueue force。";
    public static final String SKIP_NO_PERMISSION = "§b[起床战争] §c你没有权限使用 /bwskip。";
    public static final String SKIP_STARTED = "§b[起床战争] §a已跳过倒计时并开始对局。";
    public static final String FORCE_NEED_TWO = "§b[起床战争] §c匹配队列中至少需要 2 名玩家才能强制开始。";
    public static final String NOT_ENOUGH_PLAYERS = "§b[起床战争] §c人数不足，无法开始对局。";
    public static final String FORCE_STARTED = "§b[起床战争] §a已强制开始对局。";
    public static final String FORCE_DEFERRED = "§b[起床战争] §e无法立即开始（竞技场忙碌或尚未就绪），稍后将自动重试。";
    public static final String FORCE_FAILED = "§b[起床战争] §c对局启动失败，玩家已返回队列。";
    public static final String STOP_NO_PERMISSION = "§b[起床战争] §c你没有权限使用 /bwstop。";
    public static final String STOP_ONLY_PLAYERS = "§b[起床战争] §c只有对局中的玩家可以使用 /bwstop。";
    public static final String STOP_NOT_IN_MATCH = "§b[起床战争] §c你当前不在对局中。";
    public static final String MATCH_STOPPED = "§b[起床战争] §e管理员已结束当前对局。";

    public static final String LOBBY_TELEPORT_FAILED = "§c等待大厅未加载，无法传送。";
    public static final String LOBBY_TRANSFER_DISABLED = "§c大厅服务器未配置，无法返回大厅。";
    public static final String LOBBY_TRANSFER_SENDING = "§e正在前往大厅服务器 §f%server%§e...";
    public static final String LOBBY_TRANSFER_FAILED = "§c返回大厅失败，请稍后再试。";
    public static final String LOBBY_ITEM_NAME = "§c返回大厅";
    public static final String LOBBY_ITEM_LORE = "§7右键返回大厅服务器";
    public static final String PLAY_AGAIN_ITEM_NAME = "§a再来一局";
    public static final String PLAY_AGAIN_ITEM_LORE = "§7右键离开当前对局并重新匹配";
    public static final String RECONNECT_ITEM_NAME = "§a重新加入菜单";
    public static final String RECONNECT_ITEM_LORE = "§7右键打开重连菜单";
    public static final String RECONNECT_MENU_TITLE = "§8重新连接对局";
    public static final String RECONNECT_REJOIN_NAME = "§a重新加入对局";
    public static final String RECONNECT_REJOIN_LORE = "§7点击重新加入上一局（需等待 10 秒重生）";
    public static final String RECONNECT_REMATCH_NAME = "§e重新匹配";
    public static final String RECONNECT_REMATCH_LORE = "§7放弃上一局并加入新的匹配队列";
    public static final String RECONNECT_RESPAWN_START = "§a正在重新加入对局，将在 §e%s% §a秒后重生！";
    public static final String RECONNECT_BED_LOST = "§e你所在队伍的床已被破坏，无法重新加入，你现在为观战者。";
    public static final String RECONNECT_MATCH_ENDED = "§c上一局对局已经结束。";
    public static final String RECONNECT_NO_BED_SPECTATING = "§e你所在队伍的床已被破坏，你现在正在观战上一局对局。";

    public static final String SHOP_TITLE = "§8物品商店";
    public static final String UPGRADE_TITLE = "§8升级与陷阱";
    public static final String SHOP_PRICE = "§7价格: ";
    public static final String SHOP_CLICK_TO_BUY = "§e点击购买";
    public static final String SHOP_INSUFFICIENT_LORE = "§c材料不足！需要 %n% 个%currency%";
    public static final String SHOP_OWNED_LORE = "§a已拥有";
    public static final String SHOP_QUICK_BUY_ADD_LORE = "§bShift + 点击加入快捷购买";
    public static final String SHOP_QUICK_BUY_REMOVE_LORE = "§bShift + 点击移出快捷购买";
    public static final String SHOP_QUICK_BUY_EMPTY_NAME = "§c空槽位!";
    public static final String SHOP_QUICK_BUY_EMPTY_LORE = "§7这是快捷购买槽位";
    public static final String SHOP_QUICK_BUY_EMPTY_HINT = "§bShift + 点击商店物品加入";
    public static final String SHOP_QUICK_BUY_SELECT_TITLE = "§8选择快捷购买槽位";
    public static final String SHOP_QUICK_BUY_REPLACE_LORE = "§e点击替换!";
    public static final String SHOP_QUICK_BUY_SET_LORE = "§e点击设置!";
    public static final String SHOP_QUICK_BUY_PREVIEW_LORE = "§e正在添加到快捷购买";
    public static final String SHOP_QUICK_BUY_BACK = "§c返回快捷购买";
    public static final String SHOP_QUICK_BUY_BACK_LORE = "§7点击返回";
    public static final String SHOP_PURCHASED = "§a已购买 §6%item%";
    public static final String SHOP_NOT_IN_MATCH = "§c你当前不在对局中，无法购买。";
    public static final String SHOP_CLOSED = "§c对局已结束，商店已关闭。";
    public static final String SHOP_NOT_IN_TEAM = "§c你不属于任何队伍，无法购买。";
    public static final String SHOP_INSUFFICIENT = "§c材料不足！需要 %n% 个%currency%。";
    public static final String SHOP_ALREADY_OWNED = "§a已拥有该物品。";
    public static final String KILL_RESOURCE_GAIN = "%color%+%n% %item%";
    public static final String ENDER_CHEST_DROPPED = "§e%player% §7的末影箱物品已掉落在基地资源点！";
    public static final String DEATH_KILLED = "§7玩家 %killer%§7 杀了 %victim%§7！";
    public static final String DEATH_SELF = "§7玩家 %victim%§7 死了！";
    public static final String DEATH_VOID_SELF = "§7%victim%§7 掉入了虚空。";
    public static final String DEATH_VOID_KILLER = "§7%victim%§7 被 %killer%§7 击入虚空。";
    public static final String DEATH_FALL_SELF = "§7%victim%§7 从高处摔落。";
    public static final String DEATH_FALL_KILLER = "§7%victim%§7 被 %killer%§7 击落悬崖。";
    public static final String DEATH_MOB_SELF = "§7%victim%§7 被 %mob%§7 击杀。";
    public static final String DEATH_MOB_KILLER = "§7%victim%§7 被 %killer%§7 的 %mob%§7 击杀。";
    public static final String DEATH_BOW_KILLER = "§7%victim%§7 被 %killer%§7 射杀。";
    public static final String DEATH_EXPLOSION_KILLER = "§7%victim%§7 被 %killer%§7 炸死。";
    public static final String DEATH_FINAL_SUFFIX = " §b§l最终击杀！";
    public static final String RESPAWN_COUNTDOWN_TITLE = "§c§l你死了！";
    public static final String RESPAWN_COUNTDOWN = "§e你将在 §c%s% §e秒后重生！";
    public static final String RESPAWNED_TITLE = "§a§l重生！";
    public static final String RESPAWNED = "§e你已重生！";
    public static final String TIMELINE_GENERATOR_UPGRADE = "§b%resource% §e生成点已升级到 §c%tier% 级！";
    public static final String TIMELINE_BEDS_DESTROYED = "§c§l所有床已被摧毁！";
    public static final String TIMELINE_BEDS_DESTROYED_SUBTITLE = "§f所有队伍都无法再重生！";
    public static final String TIMELINE_SUDDEN_DEATH = "§c§l突然死亡！ §7- §f末影龙已被释放！";
    public static final String TIMELINE_DRAGON_LINE = "%team% §7- §6+%n% 条末影龙";
    public static final String TIMELINE_SUDDEN_DEATH_SUBTITLE = "§f末影龙已被释放！";
    public static final String TIMELINE_GAME_END_TITLE = "§c§l游戏结束！";
    public static final String FIREBALL_COOLDOWN = "§c请等待 %time% 秒后再投掷烈焰弹！";
    public static final String MILK_IMMUNITY_ACTIONBAR = "§e30 秒内不会触发陷阱";

    public static final String SPAWN_PROTECTED = "§c出生点保护区内不能放置方块或水流。";

    public static final String TEAM_CHEST_LOCKED = "§c这不是你们队伍的团队箱子。";
    public static final String CHEST_NAME_TEAM = "团队箱子";
    public static final String CHEST_NAME_ENDER = "末影箱";
    public static final String CHEST_DEPOSIT_BLOCKED = "§c工具、武器和装备无法存入箱子！";
    public static final String CHEST_DEPOSIT_FULL = "§c箱子已满，无法存入物品。";

    public static final String CHAT_PLAYER_ONLY = "§c只有玩家可以使用聊天命令。";
    public static final String CHAT_USAGE = "§c用法：/%command% <消息>";
    public static final String CHAT_START_ONLY = "§c对局开始后才能使用 /%command%。";
    public static final String TEAM_CHAT = "%level%§9§l[队伍] %team% §f%player%§7: §f%message%";
    public static final String ALL_CHAT = "%level%§b§l[全局] §f%player%§7: §f%message%";
    public static final String LOBBY_CHAT = "%level%§f%player%§7: §f%message%";
    public static final String SHOUT_CHAT = "%level%§6§l[喊话] %team% §6%player%§7: §e%message%";
    public static final String SHOUT_COOLDOWN = "§c喊话冷却中，还需 %s% 秒。";
    public static final String CHEST_DEPOSITED = "§a已存入 §f%n% §a个物品到%name%。";

    public static final String UPGRADE_BOUGHT = "§a%player% 购买了 §6%name%";
    public static final String TRAP_BOUGHT = "§a%player% 购买了陷阱 §6%name%";
    public static final String UPGRADE_MAXED = "§c该项升级已满级。";
    public static final String UPGRADE_INSUFFICIENT = "§c钻石不足！需要 %n% 个钻石。";
    public static final String UPGRADE_NOT_IN_MATCH = "§c你当前不在对局中。";
    public static final String TRAP_QUEUE_FULL = "§c陷阱队列已满（最多 3 个）。";
    public static final String UPGRADE_OWNED = "§a已拥有";
    public static final String UPGRADE_EMPTY_TRAP_SLOT = "空陷阱槽位";
    public static final String UPGRADE_CLICK_TO_BUY = "§e点击购买";
    public static final String UPGRADE_LEVEL_FORMAT = "§7等级: §f%level%§7/§f%max%";
    public static final String UPGRADE_PRICE_FORMAT = "§7价格: §b%cost% 钻石";
    public static final String TRAP_PRICE_FORMAT = "§7价格: §b%cost% 钻石";

    public static final String TRAP_TITLE = "§c§l陷阱触发！";
    public static final String TRAP_TRIGGERED_TRAP = "§c陷阱触发：§e陷阱！§c对 §f%player% §c施加了失明与缓慢。";
    public static final String TRAP_TRIGGERED_COUNTER = "§c陷阱触发：§e反击陷阱§c已为基地内队友提供速度与跳跃提升。";
    public static final String TRAP_TRIGGERED_ALARM = "§c陷阱触发：§e警报陷阱§c发现了入侵者 §f%player% §c（%team%）。";
    public static final String TRAP_TRIGGERED_FATIGUE = "§c陷阱触发：§e挖掘疲劳陷阱§c对 §f%player% §c施加了挖掘疲劳。";

    public static final String SHOP_FIREBALL_LORE = "§7右键发射火球";
    public static final String SHOP_BEDBUG_LORE = "§7投掷后生成蠹虫";
    public static final String SHOP_DREAM_DEFENDER_LORE = "§7生成梦境守卫协助防守";
    public static final String SHOP_TNT_LORE = "§7放置后立即点燃爆炸";
    public static final String SHOP_WATER_BUCKET_LORE = "§7放置水桶阻挡敌人";
    public static final String SHOP_BRIDGE_EGG_LORE = "§7投掷后生成队伍羊毛桥";
    public static final String SHOP_MAGIC_MILK_LORE = "§7饮用后 30 秒内免疫陷阱";
    public static final String SHOP_SPONGE_LORE = "§7放置后吸收附近的水";
    public static final String SHOP_WIND_CHARGE_LORE = "§7右键投掷风弹";
    public static final String SHOP_SPEED_POTION_LORE = "§9速度 II（45 秒）";
    public static final String SHOP_JUMP_POTION_LORE = "§9跳跃提升 V（45 秒）";
    public static final String SHOP_INVISIBILITY_POTION_LORE = "§9隐身（30 秒）";
    public static final String SHOP_SHEARS_LORE = "§7永久保留，死亡不丢失";
    public static final String SHOP_SHIELD_LORE = "§7永久保留，死亡不丢失";
    public static final String SHOP_PERMANENT_ARMOR_LORE = "§7永久保留，死亡不丢失";

    public static String fmt(String template, String... pairs) {
        String result = template;
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            result = result.replace(pairs[i], pairs[i + 1]);
        }
        return result;
    }

    public static String stripColor(String text) {
        return text == null ? "" : text.replaceAll("§.", "");
    }
}

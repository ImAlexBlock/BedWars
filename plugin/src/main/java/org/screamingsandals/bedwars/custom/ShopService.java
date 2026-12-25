package org.screamingsandals.bedwars.custom;

import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionType;
import org.screamingsandals.bedwars.game.Game;
import org.screamingsandals.bedwars.api.game.GameStatus;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Item shop purchases, permanent armor/tools, custom item creation and
 * per-player gear application.
 */
public class ShopService {

    public static final class Offer {
        public final ShopCatalog.Item item;
        public final String displayName;
        public final ShopCatalog.Price price;
        public final boolean owned;
        public final boolean affordable;
        public final String iconMaterial;
        public final int amount;

        Offer(ShopCatalog.Item item, String displayName, ShopCatalog.Price price,
              boolean owned, boolean affordable, String iconMaterial, int amount) {
            this.item = item;
            this.displayName = displayName;
            this.price = price;
            this.owned = owned;
            this.affordable = affordable;
            this.iconMaterial = iconMaterial;
            this.amount = amount;
        }
    }

    private final MatchRuntime runtime;
    private final NamespacedKey shopIdKey;
    private final QuickBuyStore quickBuyStore;

    public ShopService(MatchRuntime runtime, QuickBuyStore quickBuyStore) {
        this.runtime = runtime;
        this.shopIdKey = new NamespacedKey("bedwarsmatch", "shop_id");
        this.quickBuyStore = quickBuyStore;
    }

    public ShopCatalog.Item[] quickBuy(java.util.UUID id) {
        return quickBuyStore.get(id);
    }

    public void setQuickBuySlot(java.util.UUID id, int slot, ShopCatalog.Item item) {
        quickBuyStore.setSlot(id, slot, item);
    }

    public NamespacedKey shopIdKey() {
        return shopIdKey;
    }

    public String shopId(ItemStack stack) {
        if (stack == null || !stack.hasItemMeta()) {
            return null;
        }
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) {
            return null;
        }
        return meta.getPersistentDataContainer().get(shopIdKey, PersistentDataType.STRING);
    }

    public MatchSession sessionOf(Player player) {
        if (player == null) {
            return null;
        }
        Game game = runtime.gameOf(player);
        if (game == null) {
            return null;
        }
        MatchSession session = runtime.activeSession(game);
        if (session == null || !session.hasPlayer(player.getUniqueId())) {
            return null;
        }
        return session;
    }

    public static boolean isGameEnding(Game game) {
        if (game == null) {
            return false;
        }
        try {
            GameStatus status = game.getStatus();
            return status == GameStatus.GAME_END_CELEBRATING || status == GameStatus.REBUILDING;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean isMatchEnding(MatchSession session) {
        if (session == null) {
            return true;
        }
        if (session.winAwarded || session.aborting) {
            return true;
        }
        return isGameEnding(session.game);
    }

    public boolean canInteract(Player player) {
        MatchSession session = sessionOf(player);
        return session != null && !isMatchEnding(session);
    }

    public Offer offer(Player player, MatchSession session, ShopCatalog.Item item) {
        PlayerState state = session == null ? new PlayerState() : session.playerState(player.getUniqueId());
        boolean big = session != null && session.isBigMode();
        ShopCatalog.Price price = ShopCatalog.price(item, big);
        String display = item.displayName;
        String icon = item.iconMaterial;
        int amount = item.amount;
        boolean owned = false;
        if (session != null) {
            switch (item) {
                case PICKAXE -> {
                    int next = state.pickaxeTier + 1;
                    if (next > 4) {
                        owned = true;
                        ShopCatalog.ToolTier tier = ShopCatalog.PICKAXES[3];
                        price = tier.price();
                        display = tier.name;
                        icon = tier.material;
                    } else {
                        ShopCatalog.ToolTier tier = ShopCatalog.PICKAXES[next - 1];
                        price = tier.price();
                        display = tier.name;
                        icon = tier.material;
                    }
                }
                case AXE -> {
                    int next = state.axeTier + 1;
                    if (next > 4) {
                        owned = true;
                        ShopCatalog.ToolTier tier = ShopCatalog.AXES[3];
                        price = tier.price();
                        display = tier.name;
                        icon = tier.material;
                    } else {
                        ShopCatalog.ToolTier tier = ShopCatalog.AXES[next - 1];
                        price = tier.price();
                        display = tier.name;
                        icon = tier.material;
                    }
                }
                case SHEARS -> owned = state.shears;
                case SHIELD -> owned = state.shield;
                case CHAINMAIL_ARMOR -> owned = state.armorTier >= 1;
                case IRON_ARMOR -> owned = state.armorTier >= 2;
                case DIAMOND_ARMOR -> owned = state.armorTier >= 3;
                case NETHERITE_ARMOR -> owned = state.armorTier >= 4;
                default -> {
                }
            }
        }
        boolean affordable = !owned && price != null
                && countMaterial(player, currencyMaterial(price.currency)) >= price.cost;
        return new Offer(item, display, price, owned, affordable, icon, amount);
    }

    public boolean purchase(Player player, ShopCatalog.Item item) {
        MatchSession session = sessionOf(player);
        if (session == null) {
            player.sendMessage(Messages.SHOP_NOT_IN_MATCH);
            return false;
        }
        if (isMatchEnding(session)) {
            player.sendMessage(Messages.SHOP_CLOSED);
            return false;
        }
        String teamKey = session.teamKey(player);
        if (teamKey == null) {
            player.sendMessage(Messages.SHOP_NOT_IN_TEAM);
            return false;
        }
        PlayerState state = session.playerState(player.getUniqueId());
        Offer offer = offer(player, session, item);
        if (offer.owned) {
            player.sendMessage(Messages.SHOP_ALREADY_OWNED);
            return false;
        }
        if (offer.price == null || !hasCurrency(player, offer.price.currency, offer.price.cost)) {
            ShopCatalog.Price price = offer.price == null ? ShopCatalog.price(item, session.isBigMode()) : offer.price;
            player.sendMessage(Messages.fmt(
                    Messages.SHOP_INSUFFICIENT,
                    "%n%", String.valueOf(price.cost),
                    "%currency%", price.currency.displayName));
            return false;
        }
        takeCurrency(player, offer.price.currency, offer.price.cost);

        switch (item) {
            case STONE_SWORD ->
                    replaceWoodenSword(player, buildSword(Material.STONE_SWORD, session, teamKey));
            case IRON_SWORD ->
                    replaceWoodenSword(player, buildSword(Material.IRON_SWORD, session, teamKey));
            case DIAMOND_SWORD ->
                    replaceWoodenSword(player, buildSword(Material.DIAMOND_SWORD, session, teamKey));
            case NETHERITE_SWORD ->
                    replaceWoodenSword(player, buildSword(Material.NETHERITE_SWORD, session, teamKey));
            case MACE ->
                    replaceWoodenSword(player, buildMace());
            case PICKAXE -> {
                state.pickaxeTier = Math.min(4, state.pickaxeTier + 1);
                replaceTool(player, true, buildTool(ShopCatalog.PICKAXES[state.pickaxeTier - 1], session, teamKey));
            }
            case AXE -> {
                state.axeTier = Math.min(4, state.axeTier + 1);
                replaceTool(player, false, buildTool(ShopCatalog.AXES[state.axeTier - 1], session, teamKey));
            }
            case SHEARS -> {
                state.shears = true;
                giveItem(player, buildShears());
            }
            case SHIELD -> {
                state.shield = true;
                giveItem(player, buildShield());
            }
            case CHAINMAIL_ARMOR, IRON_ARMOR, DIAMOND_ARMOR, NETHERITE_ARMOR -> {
                state.armorTier = ShopCatalog.armorTier(item);
                applyArmor(player, session);
            }
            default -> giveItem(player, buildItem(item, session, teamKey));
        }
        applySharpness(player, session);
        player.sendMessage(Messages.fmt(Messages.SHOP_PURCHASED, "%item%", offer.displayName));
        player.playSound(player.getLocation(), Sound.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0f, 1.0f);
        return true;
    }

    private void replaceWoodenSword(Player player, ItemStack replacement) {
        replaceMatching(player, stack -> stack.getType() == Material.WOODEN_SWORD, replacement);
    }

    private void replaceTool(Player player, boolean pickaxe, ItemStack replacement) {
        replaceMatching(player, stack -> {
            String name = stack.getType().name();
            return pickaxe ? name.endsWith("_PICKAXE") : name.endsWith("_AXE");
        }, replacement);
    }

    private void replaceMatching(Player player, java.util.function.Predicate<ItemStack> match,
                                 ItemStack replacement) {
        PlayerInventory inventory = player.getInventory();
        int targetSlot = -1;
        for (int slot = 0; slot < 36; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack == null || stack.getType() == Material.AIR || !match.test(stack)) {
                continue;
            }
            if (targetSlot < 0) {
                targetSlot = slot;
            } else {
                inventory.setItem(slot, null);
            }
        }
        if (targetSlot >= 0) {
            inventory.setItem(targetSlot, replacement);
        } else {
            giveItem(player, replacement);
        }
    }

    // ------------------------------------------------------------------
    // Currency helpers
    // ------------------------------------------------------------------

    public static Material currencyMaterial(ShopCatalog.Currency currency) {
        return switch (currency) {
            case IRON -> Material.IRON_INGOT;
            case GOLD -> Material.GOLD_INGOT;
            case DIAMOND -> Material.DIAMOND;
            case EMERALD -> Material.EMERALD;
        };
    }

    public static int countMaterial(Player player, Material material) {
        int total = 0;
        for (ItemStack stack : player.getInventory().getContents()) {
            if (stack != null && stack.getType() == material) {
                total += stack.getAmount();
            }
        }
        return total;
    }

    public static boolean hasCurrency(Player player, ShopCatalog.Currency currency, int amount) {
        return countMaterial(player, currencyMaterial(currency)) >= amount;
    }

    public static boolean takeCurrency(Player player, ShopCatalog.Currency currency, int amount) {
        return removeMaterial(player, currencyMaterial(currency), amount);
    }

    public static boolean removeMaterial(Player player, Material material, int amount) {
        if (amount <= 0) {
            return true;
        }
        if (countMaterial(player, material) < amount) {
            return false;
        }
        int remaining = amount;
        PlayerInventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getSize() && remaining > 0; i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack == null || stack.getType() != material) {
                continue;
            }
            int take = Math.min(remaining, stack.getAmount());
            int left = stack.getAmount() - take;
            remaining -= take;
            if (left <= 0) {
                inventory.setItem(i, null);
            } else {
                stack.setAmount(left);
                inventory.setItem(i, stack);
            }
        }
        return remaining <= 0;
    }

    // ------------------------------------------------------------------
    // Gear application
    // ------------------------------------------------------------------

    public void applyArmor(Player player, MatchSession session) {
        String teamKey = session.teamKey(player);
        if (teamKey == null) {
            return;
        }
        PlayerState state = session.playerState(player.getUniqueId());
        if (state.invisibilityArmorHidden) {
            player.getInventory().setArmorContents(new ItemStack[4]);
            return;
        }
        TeamState team = session.teamState(teamKey);
        int protection = team == null ? 0 : team.protection;
        Color leatherColor = "Red".equals(teamKey) ? Color.fromRGB(0xAA0000) : Color.fromRGB(0x0000AA);

        ItemStack helmet = armorPiece(Material.LEATHER_HELMET, protection, leatherColor);
        ItemStack chestplate = armorPiece(Material.LEATHER_CHESTPLATE, protection, leatherColor);
        Material legsMaterial;
        Material bootsMaterial;
        switch (state.armorTier) {
            case 4 -> {
                legsMaterial = Material.NETHERITE_LEGGINGS;
                bootsMaterial = Material.NETHERITE_BOOTS;
            }
            case 3 -> {
                legsMaterial = Material.DIAMOND_LEGGINGS;
                bootsMaterial = Material.DIAMOND_BOOTS;
            }
            case 2 -> {
                legsMaterial = Material.IRON_LEGGINGS;
                bootsMaterial = Material.IRON_BOOTS;
            }
            case 1 -> {
                legsMaterial = Material.CHAINMAIL_LEGGINGS;
                bootsMaterial = Material.CHAINMAIL_BOOTS;
            }
            default -> {
                legsMaterial = Material.LEATHER_LEGGINGS;
                bootsMaterial = Material.LEATHER_BOOTS;
            }
        }
        ItemStack leggings = armorPiece(legsMaterial, protection,
                legsMaterial == Material.LEATHER_LEGGINGS ? leatherColor : null);
        ItemStack boots = armorPiece(bootsMaterial, protection,
                bootsMaterial == Material.LEATHER_BOOTS ? leatherColor : null);
        PlayerInventory inventory = player.getInventory();
        inventory.setHelmet(helmet);
        inventory.setChestplate(chestplate);
        inventory.setLeggings(leggings);
        inventory.setBoots(boots);
    }

    private ItemStack armorPiece(Material material, int protection, Color leatherColor) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.setUnbreakable(true);
            if (protection > 0) {
                meta.addEnchant(Enchantment.PROTECTION, protection, true);
            }
            if (leatherColor != null && meta instanceof LeatherArmorMeta leather) {
                leather.setColor(leatherColor);
            }
            stack.setItemMeta(meta);
        }
        return stack;
    }

    public void applySharpness(Player player, MatchSession session) {
        String teamKey = session.teamKey(player);
        if (teamKey == null) {
            return;
        }
        TeamState team = session.teamState(teamKey);
        int level = team == null ? 0 : team.sharpness;
        if (level <= 0) {
            return;
        }
        for (ItemStack stack : player.getInventory().getContents()) {
            if (stack == null || !isSwordOrAxe(stack.getType())) {
                continue;
            }
            ItemMeta meta = stack.getItemMeta();
            if (meta == null) {
                continue;
            }
            if (meta.getEnchantLevel(Enchantment.SHARPNESS) < level) {
                meta.addEnchant(Enchantment.SHARPNESS, level, true);
                stack.setItemMeta(meta);
            }
        }
    }

    public void applyTeamGear(Player player, MatchSession session) {
        applySharpness(player, session);
        applyArmor(player, session);
    }

    public void giveStarterKit(Player player, MatchSession session) {
        if (session == null || session.teamKey(player) == null) {
            return;
        }
        player.getInventory().clear();
        player.getInventory().setArmorContents(new ItemStack[4]);
        for (PotionEffect effect : new ArrayList<>(player.getActivePotionEffects())) {
            player.removePotionEffect(effect.getType());
        }
        session.playerState(player.getUniqueId());
        giveItem(player, woodenSword(session, session.teamKey(player)));
        applyArmor(player, session);
    }

    public void rebuildRespawnKit(Player player, MatchSession session) {
        if (session == null) {
            return;
        }
        String teamKey = session.teamKey(player);
        if (teamKey == null) {
            return;
        }
        PlayerState state = session.playerState(player.getUniqueId());
        state.invisibilityArmorHidden = false;
        player.getInventory().clear();
        player.getInventory().setArmorContents(new ItemStack[4]);
        giveItem(player, woodenSword(session, teamKey));
        if (state.pickaxeTier > 0) {
            giveItem(player, buildTool(ShopCatalog.PICKAXES[Math.min(4, state.pickaxeTier) - 1], session, teamKey));
        }
        if (state.axeTier > 0) {
            giveItem(player, buildTool(ShopCatalog.AXES[Math.min(4, state.axeTier) - 1], session, teamKey));
        }
        if (state.shears) {
            giveItem(player, buildShears());
        }
        if (state.shield) {
            giveItem(player, buildShield());
        }
        applyArmor(player, session);
    }

    public void ensureStarterSword(Player player, MatchSession session) {
        if (player == null || !player.isOnline() || player.isDead() || session == null) {
            return;
        }
        String teamKey = session.teamKey(player);
        if (teamKey == null) {
            return;
        }
        PlayerInventory inventory = player.getInventory();
        boolean hasWoodSword = false;
        boolean hasBetterSword = false;
        for (ItemStack stack : inventory.getContents()) {
            if (stack == null || stack.getType().isAir()) {
                continue;
            }
            Material type = stack.getType();
            if (type == Material.WOODEN_SWORD) {
                hasWoodSword = true;
            } else if (type.name().endsWith("_SWORD")) {
                hasBetterSword = true;
            }
        }
        ItemStack cursor = player.getItemOnCursor();
        if (cursor != null && !cursor.getType().isAir()) {
            Material cursorType = cursor.getType();
            if (cursorType == Material.WOODEN_SWORD) {
                hasWoodSword = true;
            } else if (cursorType.name().endsWith("_SWORD")) {
                hasBetterSword = true;
            }
        }
        if (hasBetterSword && hasWoodSword) {
            for (int i = 0; i < inventory.getSize(); i++) {
                ItemStack stack = inventory.getItem(i);
                if (stack != null && stack.getType() == Material.WOODEN_SWORD) {
                    inventory.setItem(i, null);
                }
            }
        } else if (!hasBetterSword && !hasWoodSword) {
            giveItem(player, woodenSword(session, teamKey));
        }
    }

    private ItemStack woodenSword(MatchSession session, String teamKey) {
        ItemStack stack = new ItemStack(Material.WOODEN_SWORD);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.setDisplayName("§r木剑");
            meta.setUnbreakable(true);
            TeamState team = session.teamState(teamKey);
            if (team != null && team.sharpness > 0) {
                meta.addEnchant(Enchantment.SHARPNESS, team.sharpness, true);
            }
            stack.setItemMeta(meta);
        }
        return stack;
    }

    // ------------------------------------------------------------------
    // Item builders
    // ------------------------------------------------------------------

    public ItemStack buildTool(ShopCatalog.ToolTier tier, MatchSession session, String teamKey) {
        ItemStack stack = new ItemStack(Material.valueOf(tier.material));
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.setUnbreakable(true);
            if (tier.efficiency > 0) {
                meta.addEnchant(Enchantment.EFFICIENCY, tier.efficiency, true);
            }
            int sharpness = tier.sharpness;
            TeamState team = session.teamState(teamKey);
            if (team != null && team.sharpness > 0) {
                sharpness = Math.max(sharpness, team.sharpness);
            }
            if (sharpness > 0) {
                meta.addEnchant(Enchantment.SHARPNESS, sharpness, true);
            }
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private ItemStack buildShears() {
        ItemStack stack = new ItemStack(Material.SHEARS);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.setUnbreakable(true);
            meta.setLore(List.of(Messages.SHOP_SHEARS_LORE));
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private ItemStack buildShield() {
        ItemStack stack = new ItemStack(Material.SHIELD);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.setUnbreakable(true);
            meta.setLore(List.of(Messages.SHOP_SHIELD_LORE));
            stack.setItemMeta(meta);
        }
        return stack;
    }

    public ItemStack buildItem(ShopCatalog.Item item, MatchSession session, String teamKey) {
        boolean big = session != null && session.isBigMode();
        ShopCatalog.Price price = ShopCatalog.price(item, big);
        return switch (item) {
            case WOOL -> new ItemStack(teamMaterial(teamKey, Material.WHITE_WOOL, Material.RED_WOOL, Material.BLUE_WOOL),
                    item.amount);
            case HARDENED_CLAY -> new ItemStack(teamMaterial(teamKey, Material.TERRACOTTA,
                    Material.RED_TERRACOTTA, Material.BLUE_TERRACOTTA), item.amount);
            case BLAST_PROOF_GLASS -> new ItemStack(teamMaterial(teamKey, Material.GLASS,
                    Material.RED_STAINED_GLASS, Material.BLUE_STAINED_GLASS), item.amount);
            case END_STONE -> new ItemStack(Material.END_STONE, item.amount);
            case LADDER -> new ItemStack(Material.LADDER, item.amount);
            case OAK_PLANKS -> new ItemStack(Material.OAK_PLANKS, item.amount);
            case OBSIDIAN -> new ItemStack(Material.OBSIDIAN, item.amount);
            case STONE_SWORD -> buildSword(Material.STONE_SWORD, session, teamKey);
            case IRON_SWORD -> buildSword(Material.IRON_SWORD, session, teamKey);
            case DIAMOND_SWORD -> buildSword(Material.DIAMOND_SWORD, session, teamKey);
            case NETHERITE_SWORD -> buildSword(Material.NETHERITE_SWORD, session, teamKey);
            case MACE -> buildMace();
            case KNOCKBACK_STICK -> knockbackStick();
            case BOW -> buildBow(0, 0);
            case POWER_BOW -> buildBow(1, 0);
            case PUNCH_BOW -> buildBow(1, 1);
            case ARROW -> new ItemStack(Material.ARROW, item.amount);
            case SPEED_POTION -> buildPotion(item, Messages.SHOP_SPEED_POTION_LORE);
            case JUMP_POTION -> buildPotion(item, Messages.SHOP_JUMP_POTION_LORE);
            case INVISIBILITY_POTION -> buildPotion(item, Messages.SHOP_INVISIBILITY_POTION_LORE);
            case GOLDEN_APPLE -> new ItemStack(Material.GOLDEN_APPLE, item.amount);
            case ENDER_PEARL -> new ItemStack(Material.ENDER_PEARL, item.amount);
            case SPONGE -> customItem(new ItemStack(Material.SPONGE, item.amount), item, Messages.SHOP_SPONGE_LORE);
            case WIND_CHARGE -> customItem(new ItemStack(Material.WIND_CHARGE, item.amount), item,
                    Messages.SHOP_WIND_CHARGE_LORE);
            case BEDBUG -> customItem(new ItemStack(Material.SNOWBALL, 1), item, Messages.SHOP_BEDBUG_LORE);
            case DREAM_DEFENDER -> customItem(new ItemStack(Material.IRON_GOLEM_SPAWN_EGG, 1), item,
                    Messages.SHOP_DREAM_DEFENDER_LORE);
            case FIREBALL -> customItem(new ItemStack(Material.FIRE_CHARGE, 1), item, Messages.SHOP_FIREBALL_LORE);
            case TNT -> customItem(new ItemStack(Material.TNT, 1), item, Messages.SHOP_TNT_LORE);
            case WATER_BUCKET -> customItem(new ItemStack(Material.WATER_BUCKET, 1), item, Messages.SHOP_WATER_BUCKET_LORE);
            case BRIDGE_EGG -> customItem(new ItemStack(Material.EGG, 1), item, Messages.SHOP_BRIDGE_EGG_LORE);
            case MAGIC_MILK -> customItem(new ItemStack(Material.MILK_BUCKET, 1), item, Messages.SHOP_MAGIC_MILK_LORE);
            case SHEARS -> buildShears();
            case SHIELD -> buildShield();
            case PICKAXE -> buildTool(ShopCatalog.PICKAXES[0], session, teamKey);
            case AXE -> buildTool(ShopCatalog.AXES[0], session, teamKey);
            case CHAINMAIL_ARMOR, IRON_ARMOR, DIAMOND_ARMOR, NETHERITE_ARMOR ->
                    new ItemStack(Material.valueOf(item.iconMaterial));
        };
    }

    private Material teamMaterial(String teamKey, Material fallback, Material red, Material blue) {
        if ("Red".equals(teamKey)) {
            return red;
        }
        if ("Blue".equals(teamKey)) {
            return blue;
        }
        return fallback;
    }

    private ItemStack customItem(ItemStack stack, ShopCatalog.Item item, String loreLine) {
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.setLore(List.of(loreLine));
            meta.getPersistentDataContainer().set(shopIdKey, PersistentDataType.STRING, item.name());
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private ItemStack buildSword(Material material, MatchSession session, String teamKey) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.setUnbreakable(true);
            TeamState team = session == null || teamKey == null ? null : session.teamState(teamKey);
            if (team != null && team.sharpness > 0) {
                meta.addEnchant(Enchantment.SHARPNESS, team.sharpness, true);
            }
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private ItemStack buildMace() {
        ItemStack stack = new ItemStack(Material.MACE);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.setUnbreakable(true);
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private ItemStack knockbackStick() {
        ItemStack stack = new ItemStack(Material.STICK);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.addEnchant(Enchantment.KNOCKBACK, 1, true);
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private ItemStack buildBow(int power, int punch) {
        ItemStack stack = new ItemStack(Material.BOW);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.setUnbreakable(true);
            if (power > 0) {
                meta.addEnchant(Enchantment.POWER, power, true);
            }
            if (punch > 0) {
                meta.addEnchant(Enchantment.PUNCH, punch, true);
            }
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private record PotionSpec(PotionEffectType type, int durationTicks, int amplifier, Color color,
                              boolean particles) {
    }

    private static PotionSpec potionSpec(ShopCatalog.Item item) {
        return switch (item) {
            case SPEED_POTION -> new PotionSpec(PotionEffectType.SPEED, 45 * 20, 1,
                    Color.fromRGB(0x33CCFF), true);
            case JUMP_POTION -> new PotionSpec(PotionEffectType.JUMP_BOOST, 45 * 20, 4,
                    Color.fromRGB(0x55FF55), true);
            case INVISIBILITY_POTION -> new PotionSpec(PotionEffectType.INVISIBILITY, 30 * 20, 0,
                    Color.fromRGB(0xB05CFF), false);
            default -> null;
        };
    }

    /** Gives the shop's potion icon the same real effect data as the bought potion. */
    public void stylePotionIcon(ItemStack stack, ShopCatalog.Item item) {
        PotionSpec spec = potionSpec(item);
        if (spec == null || stack == null) {
            return;
        }
        ItemMeta raw = stack.getItemMeta();
        if (raw instanceof PotionMeta meta) {
            applyPotionSpec(meta, spec);
            stack.setItemMeta(meta);
        }
    }

    private void applyPotionSpec(PotionMeta meta, PotionSpec spec) {
        PotionEffect effect = new PotionEffect(spec.type, spec.durationTicks, spec.amplifier,
                false, spec.particles, true);
        meta.setBasePotionType(PotionType.AWKWARD);
        meta.clearCustomEffects();
        meta.setColor(spec.color);
        meta.addCustomEffect(effect, true);
    }

    private ItemStack buildPotion(ShopCatalog.Item item, String loreLine) {
        PotionSpec spec = potionSpec(item);
        if (spec == null) {
            return new ItemStack(Material.POTION);
        }
        ItemStack stack = new ItemStack(Material.POTION);
        ItemMeta raw = stack.getItemMeta();
        if (raw instanceof PotionMeta meta) {
            applyPotionSpec(meta, spec);
            meta.setLore(List.of(loreLine));
            meta.getPersistentDataContainer().set(shopIdKey, PersistentDataType.STRING, item.name());
            stack.setItemMeta(meta);
        }
        return stack;
    }

    public void giveItem(Player player, ItemStack stack) {
        if (stack == null || stack.getType() == Material.AIR) {
            return;
        }
        Map<Integer, ItemStack> leftovers = player.getInventory().addItem(stack);
        for (ItemStack drop : leftovers.values()) {
            player.getWorld().dropItem(player.getLocation(), drop);
        }
    }

    public static boolean isSwordOrAxe(Material material) {
        if (material == null) {
            return false;
        }
        String name = material.name();
        return name.endsWith("_SWORD") || name.endsWith("_AXE");
    }

    public static boolean isPermanentGear(ItemStack stack) {
        if (stack == null) {
            return false;
        }
        Material material = stack.getType();
        String name = material.name();
        if (material == Material.WOODEN_SWORD || material == Material.SHEARS || material == Material.SHIELD) {
            return true;
        }
        if (name.endsWith("_PICKAXE") || name.endsWith("_AXE")) {
            return true;
        }
        return name.endsWith("_HELMET") || name.endsWith("_CHESTPLATE")
                || name.endsWith("_LEGGINGS") || name.endsWith("_BOOTS");
    }
}

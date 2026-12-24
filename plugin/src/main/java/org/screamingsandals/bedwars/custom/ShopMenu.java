package org.screamingsandals.bedwars.custom;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 54-slot Hypixel-style item shop GUI.
 */
public class ShopMenu implements Listener {

    public static final int[] CONTENT_SLOTS = {
            19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34,
            37, 38, 39, 40, 41, 42, 43
    };

    private static final Material FILLER_MATERIAL = Material.GRAY_STAINED_GLASS_PANE;
    private static final Material BORDER_MATERIAL = Material.GRAY_STAINED_GLASS_PANE;
    private static final Material ACTIVE_MATERIAL = Material.LIME_STAINED_GLASS_PANE;
    private static final Material FALLBACK_ICON = Material.STONE;
    private static final int CLOSE_SLOT = 8;
    private static final int[] BORDER_SLOTS = {18, 26, 27, 35, 36, 44};

    private enum IconLore {
        CATEGORY, QUICK_BUY, EDITOR_EXISTING, EDITOR_PREVIEW
    }

    private static final class ShopHolder implements InventoryHolder {
        Inventory inventory;
        ShopCatalog.Category category;
        ShopCatalog.Item pendingQuickBuy;
        final Map<Integer, ShopCatalog.Item> itemsBySlot = new HashMap<>();

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    private final ShopService shopService;

    public ShopMenu(ShopService shopService) {
        this.shopService = shopService;
    }

    public void open(Player player, ShopCatalog.Category category) {
        ShopHolder holder = new ShopHolder();
        holder.category = category;
        Inventory inventory = Bukkit.createInventory(holder, 54, Messages.SHOP_TITLE);
        holder.inventory = inventory;
        render(player, holder);
        player.openInventory(inventory);
    }

    private void openAddQuickBuy(Player player, ShopCatalog.Item item) {
        ShopHolder holder = new ShopHolder();
        holder.pendingQuickBuy = item;
        Inventory inventory = Bukkit.createInventory(holder, 54, Messages.SHOP_QUICK_BUY_SELECT_TITLE);
        holder.inventory = inventory;
        render(player, holder);
        player.openInventory(inventory);
    }

    private void render(Player player, ShopHolder holder) {
        Inventory inventory = holder.inventory;
        holder.itemsBySlot.clear();
        if (holder.pendingQuickBuy != null) {
            renderQuickBuyEditor(player, holder);
            return;
        }
        ShopCatalog.Category category = holder.category;
        for (int slot = 0; slot < 54; slot++) {
            inventory.setItem(slot, filler());
        }
        for (int slot = 9; slot <= 17; slot++) {
            inventory.setItem(slot, separator(false));
        }
        for (int slot : BORDER_SLOTS) {
            inventory.setItem(slot, border());
        }
        for (ShopCatalog.Category cat : ShopCatalog.Category.values()) {
            inventory.setItem(cat.slot(), categoryButton(cat, cat == category));
        }
        inventory.setItem(CLOSE_SLOT, closeButton());
        if (category.ordinal() < 8) {
            inventory.setItem(9 + category.ordinal(), separator(true));
        }
        if (category == ShopCatalog.Category.QUICK_BUY) {
            ShopCatalog.Item[] quickBuy = shopService.quickBuy(player.getUniqueId());
            for (int index = 0; index < ShopCatalog.QUICK_BUY_SLOTS && index < CONTENT_SLOTS.length; index++) {
                int slot = CONTENT_SLOTS[index];
                ShopCatalog.Item item = quickBuy[index];
                if (item == null) {
                    inventory.setItem(slot, quickBuyEmptySlot(
                            Messages.SHOP_QUICK_BUY_EMPTY_LORE, Messages.SHOP_QUICK_BUY_EMPTY_HINT));
                    continue;
                }
                inventory.setItem(slot, offerIcon(player, item, IconLore.QUICK_BUY));
                holder.itemsBySlot.put(slot, item);
            }
        } else {
            List<ShopCatalog.Item> items = ShopCatalog.items(category);
            int index = 0;
            for (int row = 0; row < 3 && index < items.size(); row++) {
                int rowCount = Math.min(7, items.size() - index);
                int offset = (7 - rowCount) / 2;
                for (int col = 0; col < rowCount; col++) {
                    int contentIndex = row * 7 + offset + col;
                    int slot = CONTENT_SLOTS[contentIndex];
                    ShopCatalog.Item item = items.get(index++);
                    inventory.setItem(slot, offerIcon(player, item, IconLore.CATEGORY));
                    holder.itemsBySlot.put(slot, item);
                }
            }
        }
    }

    private void renderQuickBuyEditor(Player player, ShopHolder holder) {
        Inventory inventory = holder.inventory;
        for (int slot = 0; slot < 54; slot++) {
            inventory.setItem(slot, filler());
        }
        inventory.setItem(4, offerIcon(player, holder.pendingQuickBuy, IconLore.EDITOR_PREVIEW));
        ShopCatalog.Item[] quickBuy = shopService.quickBuy(player.getUniqueId());
        for (int index = 0; index < ShopCatalog.QUICK_BUY_SLOTS && index < CONTENT_SLOTS.length; index++) {
            int slot = CONTENT_SLOTS[index];
            ShopCatalog.Item item = quickBuy[index];
            inventory.setItem(slot, item == null
                    ? quickBuyEmptySlot(Messages.SHOP_QUICK_BUY_SET_LORE)
                    : offerIcon(player, item, IconLore.EDITOR_EXISTING));
        }
        inventory.setItem(CLOSE_SLOT, backButton());
    }

    private ItemStack separator(boolean active) {
        ItemStack stack = new ItemStack(active ? ACTIVE_MATERIAL : FILLER_MATERIAL);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(active ? "§a当前分类" : "§r ");
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private ItemStack border() {
        ItemStack stack = new ItemStack(BORDER_MATERIAL);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.setDisplayName("§r ");
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private ItemStack closeButton() {
        ItemStack stack = new ItemStack(Material.BARRIER);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.setDisplayName("§c关闭商店");
            meta.setLore(List.of("§7点击关闭"));
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private ItemStack filler() {
        ItemStack stack = new ItemStack(FILLER_MATERIAL);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.setDisplayName("§r ");
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private ItemStack categoryButton(ShopCatalog.Category category, boolean active) {
        Material material = material(category.iconMaterial, Material.NETHER_STAR);
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.setDisplayName((active ? "§a§l" : "§e") + category.displayName);
            meta.setLore(List.of(active ? "§a当前分类" : "§7点击查看"));
            meta.setEnchantmentGlintOverride(active);
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private ItemStack offerIcon(Player player, ShopCatalog.Item item, IconLore loreMode) {
        MatchSession session = shopService.sessionOf(player);
        ShopService.Offer offer = shopService.offer(player, session, item);
        Material material = material(offer.iconMaterial, FALLBACK_ICON);
        if (offer.owned && item == ShopCatalog.Item.CHAINMAIL_ARMOR) {
            material = Material.CHAINMAIL_CHESTPLATE;
        }
        ItemStack stack = new ItemStack(material);
        shopService.stylePotionIcon(stack, item);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            if (item == ShopCatalog.Item.KNOCKBACK_STICK) {
                meta.addEnchant(org.bukkit.enchantments.Enchantment.KNOCKBACK, 1, true);
            }
            meta.setDisplayName("§e" + offer.displayName);
            List<String> lore = new ArrayList<>();
            if (offer.price != null) {
                lore.add(Messages.SHOP_PRICE + offer.price.display());
            }
            lore.add("");
            switch (loreMode) {
                case CATEGORY -> {
                    lore.add(Messages.SHOP_CLICK_TO_BUY);
                    lore.add(Messages.SHOP_QUICK_BUY_ADD_LORE);
                    addOwnershipLore(lore, offer);
                }
                case QUICK_BUY -> {
                    lore.add(Messages.SHOP_CLICK_TO_BUY);
                    lore.add(Messages.SHOP_QUICK_BUY_REMOVE_LORE);
                    addOwnershipLore(lore, offer);
                }
                case EDITOR_EXISTING -> lore.add(Messages.SHOP_QUICK_BUY_REPLACE_LORE);
                case EDITOR_PREVIEW -> lore.add(Messages.SHOP_QUICK_BUY_PREVIEW_LORE);
            }
            meta.setLore(lore);
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private static void addOwnershipLore(List<String> lore, ShopService.Offer offer) {
        if (offer.owned) {
            lore.add(Messages.SHOP_OWNED_LORE);
        } else if (!offer.affordable && offer.price != null) {
            lore.add(Messages.fmt(
                    Messages.SHOP_INSUFFICIENT_LORE,
                    "%n%", String.valueOf(offer.price.cost),
                    "%currency%", offer.price.currency.displayName));
        }
    }

    private ItemStack quickBuyEmptySlot(String... loreLines) {
        ItemStack stack = new ItemStack(Material.RED_STAINED_GLASS_PANE);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(Messages.SHOP_QUICK_BUY_EMPTY_NAME);
            meta.setLore(List.of(loreLines));
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private ItemStack backButton() {
        ItemStack stack = new ItemStack(Material.BARRIER);
        ItemMeta meta = stack.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(Messages.SHOP_QUICK_BUY_BACK);
            meta.setLore(List.of(Messages.SHOP_QUICK_BUY_BACK_LORE));
            stack.setItemMeta(meta);
        }
        return stack;
    }

    private static int contentIndex(int slot) {
        for (int i = 0; i < CONTENT_SLOTS.length; i++) {
            if (CONTENT_SLOTS[i] == slot) {
                return i;
            }
        }
        return -1;
    }

    private Material material(String name, Material fallback) {
        if (name == null) {
            return fallback;
        }
        Material material = Material.getMaterial(name);
        return material == null ? fallback : material;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        Inventory top = event.getView().getTopInventory();
        if (!(top.getHolder() instanceof ShopHolder holder)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        if (!shopService.canInteract(player)) {
            player.closeInventory();
            return;
        }
        if (event.getClickedInventory() == null || !(event.getClickedInventory().getHolder() instanceof ShopHolder)) {
            return;
        }
        int slot = event.getRawSlot();
        if (holder.pendingQuickBuy != null) {
            if (slot == CLOSE_SLOT) {
                open(player, ShopCatalog.Category.QUICK_BUY);
                return;
            }
            int index = contentIndex(slot);
            if (index >= 0) {
                shopService.setQuickBuySlot(player.getUniqueId(), index, holder.pendingQuickBuy);
                open(player, ShopCatalog.Category.QUICK_BUY);
            }
            return;
        }
        if (slot == CLOSE_SLOT) {
            player.closeInventory();
            return;
        }
        if (slot >= 0 && slot < ShopCatalog.Category.values().length) {
            holder.category = ShopCatalog.Category.values()[slot];
            render(player, holder);
            return;
        }
        ShopCatalog.Item item = holder.itemsBySlot.get(slot);
        if (item == null) {
            return;
        }
        if (event.isShiftClick()) {
            if (holder.category == ShopCatalog.Category.QUICK_BUY) {
                int index = contentIndex(slot);
                if (index >= 0) {
                    shopService.setQuickBuySlot(player.getUniqueId(), index, null);
                    render(player, holder);
                }
            } else {
                openAddQuickBuy(player, item);
            }
            return;
        }
        shopService.purchase(player, item);
        render(player, holder);
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder() instanceof ShopHolder) {
            event.setCancelled(true);
        }
    }
}

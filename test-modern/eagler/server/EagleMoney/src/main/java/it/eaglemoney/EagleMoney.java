package it.eaglemoney;

import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.*;

public class EagleMoney extends JavaPlugin implements Listener {

    private NamespacedKey moneyKey;
    private static final int[] VALUES = {1000, 500, 100, 50, 20, 10, 5, 2, 1};
    private static final String MENU = ChatColor.DARK_GREEN + "Cambio EagleMoney";

    @Override
    public void onEnable() {
        moneyKey = new NamespacedKey(this, "value");
        Objects.requireNonNull(getCommand("soldi")).setExecutor(this);
        getServer().getPluginManager().registerEvents(this, this);
        getLogger().info("EagleMoney attivato!");
    }

    private ItemStack createMoney(int value, int amount) {
        Material material = value >= 20 ? Material.PAPER : Material.GOLD_NUGGET;
        ItemStack item = new ItemStack(material, amount);
        ItemMeta meta = item.getItemMeta();

        meta.setDisplayName(value >= 20
                ? ChatColor.GREEN + "Banconota da " + value
                : ChatColor.GOLD + "Moneta da " + value);

        meta.setLore(List.of(ChatColor.GRAY + "EagleMoney"));
        meta.getPersistentDataContainer().set(
                moneyKey, PersistentDataType.INTEGER, value);

        item.setItemMeta(meta);
        return item;
    }

    private int getValue(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return 0;

        Integer value = item.getItemMeta()
                .getPersistentDataContainer()
                .get(moneyKey, PersistentDataType.INTEGER);

        return value != null && Arrays.stream(VALUES).anyMatch(v -> v == value)
                ? value : 0;
    }

    private int getBalance(Player player) {
        long total = 0;

        for (ItemStack item : player.getInventory().getStorageContents()) {
            int value = getValue(item);
            if (value > 0) total += (long) value * item.getAmount();
        }

        return (int) Math.min(total, Integer.MAX_VALUE);
    }

    private List<ItemStack> makeStacks(int amount, int minimumValue) {
        List<ItemStack> result = new ArrayList<>();

        for (int value : VALUES) {
            if (value > minimumValue) continue;

            int count = amount / value;
            amount %= value;

            while (count > 0) {
                int stack = Math.min(count, 64);
                result.add(createMoney(value, stack));
                count -= stack;
            }
        }

        if (amount != 0) return null;
        return result;
    }

    private boolean hasRoom(Player player, List<ItemStack> items) {
        if (items == null) return false;

        ItemStack[] simulated = player.getInventory().getStorageContents();

        for (ItemStack item : items) {
            ItemStack remaining = item.clone();

            for (int i = 0; i < simulated.length && remaining != null; i++) {
                ItemStack current = simulated[i];

                if (current == null || current.getType().isAir()) {
                    int amount = Math.min(remaining.getAmount(),
                            remaining.getMaxStackSize());
                    ItemStack placed = remaining.clone();
                    placed.setAmount(amount);
                    simulated[i] = placed;
                    remaining.setAmount(remaining.getAmount() - amount);
                    if (remaining.getAmount() <= 0) remaining = null;
                } else if (current.isSimilar(remaining)) {
                    int space = current.getMaxStackSize() - current.getAmount();
                    if (space > 0) {
                        int amount = Math.min(space, remaining.getAmount());
                        current.setAmount(current.getAmount() + amount);
                        remaining.setAmount(remaining.getAmount() - amount);
                        if (remaining.getAmount() <= 0) remaining = null;
                    }
                }
            }

            if (remaining != null) return false;
        }

        return true;
    }

    private void removeAllMoney(Player player) {
        for (int i = 0; i < player.getInventory().getStorageContents().length; i++) {
            ItemStack item = player.getInventory().getItem(i);
            if (getValue(item) > 0) {
                player.getInventory().setItem(i, null);
            }
        }
    }

    private void giveItems(Player player, List<ItemStack> items) {
        for (ItemStack item : items) {
            player.getInventory().addItem(item);
        }
    }

    private boolean replaceMoney(Player player, int newAmount, int minimumValue) {
        List<ItemStack> items = makeStacks(newAmount, minimumValue);

        if (items == null || !hasRoom(player, items)) return false;

        removeAllMoney(player);
        giveItems(player, items);
        return true;
    }

    private void openMenu(Player player) {
        Inventory menu = Bukkit.createInventory(null, 27, MENU);

        for (int i = 0; i < VALUES.length; i++) {
            int value = VALUES[i];
            ItemStack item = createMoney(value, 1);
            ItemMeta meta = item.getItemMeta();

            meta.setLore(List.of(
                    ChatColor.GRAY + "Clicca per convertire",
                    ChatColor.YELLOW + "Taglio scelto: " + value));

            item.setItemMeta(meta);
            menu.setItem(9 + i, item);
        }

        player.openInventory(menu);
    }

    @EventHandler
    public void onMenuClick(InventoryClickEvent event) {
        if (!event.getView().getTitle().equals(MENU)) return;

        event.setCancelled(true);

        if (!(event.getWhoClicked() instanceof Player player)) return;

        int slot = event.getRawSlot();
        if (slot < 0 || slot >= event.getView().getTopInventory().getSize()) return;

        ItemStack clicked = event.getCurrentItem();
        int selected = getValue(clicked);
        if (selected <= 0) return;

        int total = getBalance(player);

        if (total <= 0) {
            player.sendMessage(ChatColor.RED + "Non hai denaro da cambiare.");
            player.closeInventory();
            return;
        }

        if (!replaceMoney(player, total, selected)) {
            player.sendMessage(ChatColor.RED +
                    "Spazio insufficiente o cambio non possibile.");
            return;
        }

        player.sendMessage(ChatColor.GREEN +
                "Cambio completato! Valore totale: " + total);
        player.closeInventory();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command,
                             String label, String[] args) {

        if (!(sender instanceof Player player)) {
            sender.sendMessage("Comando riservato ai giocatori.");
            return true;
        }

        if (args.length == 0) {
            player.sendMessage(ChatColor.GOLD +
                    "Denaro fisico: " + getBalance(player));
            return true;
        }

        if (args[0].equalsIgnoreCase("cambia")) {
            openMenu(player);
            return true;
        }

        if (args[0].equalsIgnoreCase("paga")) {
            if (args.length != 3) {
                player.sendMessage("/soldi paga <giocatore> <importo>");
                return true;
            }

            Player target = Bukkit.getPlayerExact(args[1]);

            if (target == null || target.equals(player)) {
                player.sendMessage(ChatColor.RED +
                        "Giocatore non trovato o destinatario non valido.");
                return true;
            }

            int amount;
            try {
                amount = Integer.parseInt(args[2]);
                if (amount <= 0) throw new NumberFormatException();
            } catch (NumberFormatException e) {
                player.sendMessage(ChatColor.RED + "Importo non valido.");
                return true;
            }

            int balance = getBalance(player);

            if (balance < amount) {
                player.sendMessage(ChatColor.RED + "Non hai abbastanza denaro.");
                return true;
            }

            List<ItemStack> payment = makeStacks(amount, 1);
            List<ItemStack> change = makeStacks(balance - amount, 1);

            if (!hasRoom(target, payment) || !hasRoom(player, change)) {
                player.sendMessage(ChatColor.RED +
                        "Spazio insufficiente nell'inventario.");
                return true;
            }

            removeAllMoney(player);
            giveItems(player, change);
            giveItems(target, payment);

            player.sendMessage(ChatColor.GREEN +
                    "Hai pagato " + target.getName() + ": " + amount);
            target.sendMessage(ChatColor.GREEN +
                    "Hai ricevuto " + amount + " da " + player.getName());
            return true;
        }

        if (args[0].equalsIgnoreCase("admin")) {
            if (!player.hasPermission("eaglemoney.admin")) {
                player.sendMessage(ChatColor.RED + "Non hai il permesso!");
                return true;
            }

            if (args.length != 4 || !args[1].equalsIgnoreCase("give")) {
                player.sendMessage("/soldi admin give <giocatore> <importo>");
                return true;
            }

            Player target = Bukkit.getPlayerExact(args[2]);

            if (target == null) {
                player.sendMessage(ChatColor.RED + "Giocatore non trovato.");
                return true;
            }

            try {
                int amount = Integer.parseInt(args[3]);

                if (amount < 1 || amount > 1000000) {
                    throw new NumberFormatException();
                }

                List<ItemStack> items = makeStacks(amount, 1);

                if (!hasRoom(target, items)) {
                    player.sendMessage(ChatColor.RED +
                            "Inventario del giocatore pieno.");
                    return true;
                }

                giveItems(target, items);
                player.sendMessage(ChatColor.GREEN +
                        "Creati " + amount + " per " + target.getName());

            } catch (NumberFormatException e) {
                player.sendMessage(ChatColor.RED + "Importo non valido.");
            }

            return true;
        }

        player.sendMessage(ChatColor.YELLOW +
                "Comandi: /soldi, /soldi cambia, /soldi paga");
        return true;
    }
}

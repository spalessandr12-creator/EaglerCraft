package it.eaglesigns;

import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class EagleSigns extends JavaPlugin implements Listener {

    private NamespacedKey signKey;
    private NamespacedKey colorKey;
    private NamespacedKey displayKey;

    private final Set<UUID> waitingForText = new HashSet<>();
    private final Map<UUID, String> pendingText = new HashMap<>();
    private final Map<UUID, String> pendingColor = new HashMap<>();

    private static final String[] COLORS = {
        "#FFFFFF", "#FF5555", "#FFAA00",
        "#FFFF55", "#55FF55", "#55FFFF",
        "#5555FF", "#FF55FF", "#AAAAAA"
    };

    private static final Material[] COLOR_ITEMS = {
        Material.WHITE_STAINED_GLASS_PANE,
        Material.RED_STAINED_GLASS_PANE,
        Material.ORANGE_STAINED_GLASS_PANE,
        Material.YELLOW_STAINED_GLASS_PANE,
        Material.LIME_STAINED_GLASS_PANE,
        Material.CYAN_STAINED_GLASS_PANE,
        Material.BLUE_STAINED_GLASS_PANE,
        Material.MAGENTA_STAINED_GLASS_PANE,
        Material.GRAY_STAINED_GLASS_PANE
    };

    @Override
    public void onEnable() {
        signKey = new NamespacedKey(this, "advertising_sign");
        colorKey = new NamespacedKey(this, "sign_color");
        displayKey = new NamespacedKey(this, "eaglesigns_display");

        getServer().getPluginManager().registerEvents(this, this);
        getLogger().info("EagleSigns attivato!");
    }

    @Override
    public boolean onCommand(
            org.bukkit.command.CommandSender sender,
            org.bukkit.command.Command command,
            String label,
            String[] args) {

        if (args.length > 0 && args[0].equalsIgnoreCase("rimuovi-tutte")) {
            if (!sender.hasPermission("eaglesigns.admin")) {
                sender.sendMessage("Non hai il permesso!");
                return true;
            }

            int removed = 0;
            for (var world : Bukkit.getWorlds()) {
                for (Entity entity : world.getEntities()) {
                    if (entity instanceof TextDisplay display &&
                            display.getPersistentDataContainer().has(
                                    displayKey, PersistentDataType.BYTE)) {
                        display.remove();
                        removed++;
                    }
                }
            }

            sender.sendMessage("Rimosse " + removed + " insegne EagleSigns.");
            return true;
        }


        if (!(sender instanceof Player) &&
                (args.length == 0 || !args[0].equalsIgnoreCase("give"))) {
            sender.sendMessage("Usa /insegna give <giocatore> [quantita]");
            return true;
        }

        if (args.length == 0 || !args[0].equalsIgnoreCase("give")) {
            sender.sendMessage("Usa /insegna give <giocatore> [quantita]");
            return true;
        }

        if (!sender.hasPermission("eaglesigns.admin")) {
            sender.sendMessage("Non hai il permesso!");
            return true;
        }

        if (args.length < 2 || args.length > 3) {
            sender.sendMessage("Uso: /insegna give <giocatore> [quantita]");
            return true;
        }

        Player target = Bukkit.getPlayerExact(args[1]);

        if (target == null) {
            sender.sendMessage("Giocatore non trovato.");
            return true;
        }

        int amount = 1;

        if (args.length == 3) {
            try {
                amount = Integer.parseInt(args[2]);
                if (amount < 1 || amount > 64) throw new NumberFormatException();
            } catch (NumberFormatException e) {
                sender.sendMessage("Quantità non valida.");
                return true;
            }
        }

        ItemStack item = new ItemStack(Material.OAK_SIGN, amount);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text("Insegna pubblicitaria")
                .color(TextColor.fromHexString("#FFD700")));
        meta.lore(java.util.List.of(
                Component.text("Clic destro per personalizzare")
                        .color(TextColor.fromHexString("#AAAAAA"))
        ));
        meta.getPersistentDataContainer().set(
                signKey, PersistentDataType.BYTE, (byte) 1
        );
        item.setItemMeta(meta);

        target.getInventory().addItem(item);
        sender.sendMessage("Insegna consegnata a " + target.getName() + ".");
        return true;
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;

        if (event.getAction() != Action.RIGHT_CLICK_AIR &&
                event.getAction() != Action.RIGHT_CLICK_BLOCK) return;

        Player player = event.getPlayer();
        ItemStack item = player.getInventory().getItemInMainHand();

        if (!isSign(item)) return;

        event.setCancelled(true);

        if (event.getClickedBlock() != null &&
                pendingText.containsKey(player.getUniqueId())) {

            placeSign(player, event);
            return;
        }

        waitingForText.add(player.getUniqueId());
        player.sendMessage("§eScrivi in chat il testo della tua insegna.");
        player.sendMessage("§7Puoi usare una sola riga. Scrivi il testo desiderato.");
    }

    @EventHandler
    public void onChat(AsyncChatEvent event) {
        UUID id = event.getPlayer().getUniqueId();

        if (!waitingForText.contains(id)) return;

        event.setCancelled(true);

        String text = PlainTextComponentSerializer.plainText()
                .serialize(event.message()).trim();

        Bukkit.getScheduler().runTask(this, () -> {
            waitingForText.remove(id);

            if (text.isEmpty()) {
                event.getPlayer().sendMessage("§cTesto vuoto. Riprova.");
                return;
            }

            if (text.length() > 80) {
                event.getPlayer().sendMessage("§cMassimo 80 caratteri.");
                return;
            }

            pendingText.put(id, text);
            openColorMenu(event.getPlayer());
        });
    }

    private void openColorMenu(Player player) {
        Inventory inventory = Bukkit.createInventory(
                new ColorMenuHolder(), 9,
                Component.text("Scegli il colore")
        );

        for (int i = 0; i < COLORS.length; i++) {
            ItemStack pane = new ItemStack(COLOR_ITEMS[i]);
            ItemMeta meta = pane.getItemMeta();

            meta.displayName(Component.text("Colore " + (i + 1))
                    .color(TextColor.fromHexString(COLORS[i])));

            meta.getPersistentDataContainer().set(
                    colorKey, PersistentDataType.STRING, COLORS[i]
            );

            pane.setItemMeta(meta);
            inventory.setItem(i, pane);
        }

        player.openInventory(inventory);
    }

    @EventHandler
    public void onMenuClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof ColorMenuHolder)) return;

        event.setCancelled(true);

        if (!(event.getWhoClicked() instanceof Player player)) return;

        ItemStack clicked = event.getCurrentItem();
        if (clicked == null || !clicked.hasItemMeta()) return;

        String color = clicked.getItemMeta()
                .getPersistentDataContainer()
                .get(colorKey, PersistentDataType.STRING);

        if (color == null) return;

        pendingColor.put(player.getUniqueId(), color);
        player.closeInventory();
        player.sendMessage("§aColore scelto! Ora fai clic destro su un blocco con l'insegna.");
    }

    private void placeSign(Player player, PlayerInteractEvent event) {
        UUID id = player.getUniqueId();

        String text = pendingText.get(id);
        String color = pendingColor.get(id);

        if (text == null || color == null) {
            player.sendMessage("§cPrima personalizza l'insegna.");
            return;
        }

        var block = event.getClickedBlock();
        var face = event.getBlockFace();

        Vector direction = face.getDirection();
        var location = block.getLocation().add(0.5, 0.5, 0.5)
                .add(direction.clone().multiply(0.505));

        float yaw = 0;
        float pitch = 0;

        switch (face) {
            case NORTH -> yaw = 0;
            case SOUTH -> yaw = 180;
            case EAST -> yaw = 90;
            case WEST -> yaw = -90;
            case UP -> pitch = -90;
            case DOWN -> pitch = 90;
        }

        TextDisplay display = block.getWorld().spawn(
                location, TextDisplay.class
        );

        display.text(Component.text(text)
                .color(TextColor.fromHexString(color)));

        display.setBillboard(TextDisplay.Billboard.FIXED);
        display.setAlignment(TextDisplay.TextAlignment.CENTER);
        display.setBackgroundColor(Color.fromARGB(0, 0, 0, 0));
        display.setDefaultBackground(false);
        display.setSeeThrough(true);
        display.setShadowed(true);
        display.setLineWidth(400);
        display.setRotation(yaw, pitch);
        display.setPersistent(true);

        ItemStack hand = player.getInventory().getItemInMainHand();

        if (hand.getAmount() > 1) {
            hand.setAmount(hand.getAmount() - 1);
        } else {
            player.getInventory().setItemInMainHand(null);
        }

        pendingText.remove(id);
        pendingColor.remove(id);

        player.sendMessage("§aInsegna posizionata!");
    }

    private boolean isSign(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return false;

        return item.getItemMeta().getPersistentDataContainer()
                .has(signKey, PersistentDataType.BYTE);
    }

    private static class ColorMenuHolder implements InventoryHolder {
        @Override
        public Inventory getInventory() {
            return null;
        }
    }
}

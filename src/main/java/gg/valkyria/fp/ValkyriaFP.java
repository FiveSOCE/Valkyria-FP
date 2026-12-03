package gg.valkyria.fp;

import java.util.*;
import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.*;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

public final class ValkyriaFP extends JavaPlugin implements Listener {
    private final Map<String, ArmorStand> actors = new HashMap<>();
    private NamespacedKey marker;
    private final String prefix = "§5§lValkyria §8>> §r";
    @Override public void onEnable() {
        saveDefaultConfig();
        marker = new NamespacedKey(this, "simulated");
        getServer().getPluginManager().registerEvents(this,this);
        for (World w : Bukkit.getWorlds()) for (ArmorStand a : w.getEntitiesByClass(ArmorStand.class))
            if (a.getPersistentDataContainer().has(marker, PersistentDataType.STRING)) a.remove();
        refresh();
        Bukkit.getScheduler().runTaskTimer(this, this::refresh, 100L, 100L);
    }
    @Override public void onDisable() {
        actors.values().forEach(Entity::remove);
        actors.clear();
    }
    private ConfigurationSection characters() {
        ConfigurationSection s = getConfig().getConfigurationSection("characters");
        return s == null ? getConfig().createSection("characters") : s;
    }
    private void refresh() {
        for (String id : new ArrayList<>(actors.keySet())) {
            ArmorStand a = actors.get(id);
            if (!characters().getBoolean(id+".enabled",false) || !a.isValid()) {
                a.remove(); actors.remove(id);
            }
        }
        for (String id : characters().getKeys(false)) {
            if (!characters().getBoolean(id+".enabled",false) || actors.containsKey(id)) continue;
            Location loc = characters().getLocation(id+".location");
            if (loc == null || loc.getWorld() == null || !loc.getWorld().isChunkLoaded(loc.getBlockX()>>4,loc.getBlockZ()>>4)) continue;
            ArmorStand a = loc.getWorld().spawn(loc, ArmorStand.class, stand -> {
                stand.setCustomName("§7[NPC] §f"+id);
                stand.setCustomNameVisible(true);
                stand.setGravity(false);
                stand.setInvulnerable(true);
                stand.setPersistent(false);
                stand.setArms(true);
                stand.setBasePlate(false);
                stand.getPersistentDataContainer().set(marker,PersistentDataType.STRING,id);
                ItemStack head = new ItemStack(Material.PLAYER_HEAD);
                SkullMeta meta = (SkullMeta)head.getItemMeta();
                meta.setOwnerProfile(Bukkit.createPlayerProfile(UUID.nameUUIDFromBytes(("ValkyriaFP:"+id).getBytes(java.nio.charset.StandardCharsets.UTF_8)),id));
                head.setItemMeta(meta);
                stand.getEquipment().setHelmet(head);
                stand.getEquipment().setChestplate(new ItemStack(Material.LEATHER_CHESTPLATE));
                stand.getEquipment().setLeggings(new ItemStack(Material.LEATHER_LEGGINGS));
                stand.getEquipment().setBoots(new ItemStack(Material.LEATHER_BOOTS));
            });
            actors.put(id,a);
        }
    }
    @EventHandler public void damage(EntityDamageEvent e) {
        if (e.getEntity().getPersistentDataContainer().has(marker,PersistentDataType.STRING)) e.setCancelled(true);
    }
    @EventHandler public void interact(org.bukkit.event.player.PlayerArmorStandManipulateEvent e) {
        if (e.getRightClicked().getPersistentDataContainer().has(marker,PersistentDataType.STRING)) e.setCancelled(true);
    }
    private static final class Menu implements InventoryHolder {
        private Inventory inventory;
        public Inventory getInventory(){return inventory;}
    }
    private void menu(Player p) {
        Menu h=new Menu();
        h.inventory=Bukkit.createInventory(h,54,"ValkyriaFP | NPCs");
        int i=0;
        for(String id:characters().getKeys(false)){
            if(i>=54)break;
            ItemStack item=new ItemStack(characters().getBoolean(id+".enabled")?Material.LIME_DYE:Material.GRAY_DYE);
            ItemMeta meta=item.getItemMeta();
            meta.setDisplayName(id);
            meta.setLore(List.of("§7Click to toggle simulated character"));
            item.setItemMeta(meta);
            h.inventory.setItem(i++,item);
        }
        p.openInventory(h.inventory);
    }
    @EventHandler public void click(InventoryClickEvent e){
        if(!(e.getView().getTopInventory().getHolder() instanceof Menu))return;
        e.setCancelled(true);
        if(!(e.getWhoClicked() instanceof Player p)||!p.hasPermission("valkyriafp.admin")||e.getRawSlot()<0||e.getRawSlot()>=54)return;
        ItemStack item=e.getCurrentItem();
        if(item==null||!item.hasItemMeta())return;
        String id=item.getItemMeta().getDisplayName();
        if(!characters().contains(id))return;
        characters().set(id+".enabled",!characters().getBoolean(id+".enabled"));
        saveConfig(); refresh(); menu(p);
    }
    @EventHandler public void drag(org.bukkit.event.inventory.InventoryDragEvent e){
        if(e.getView().getTopInventory().getHolder() instanceof Menu)e.setCancelled(true);
    }
    @Override public boolean onCommand(CommandSender sender,Command command,String label,String[] args){
        if(!sender.hasPermission("valkyriafp.admin"))return true;
        if(args.length==0 && sender instanceof Player p){menu(p);return true;}
        if(args.length==1 && args[0].equalsIgnoreCase("list")){
            sender.sendMessage(prefix+"Simulated NPCs: "+String.join(", ",characters().getKeys(false)));return true;
        }
        if(args.length==2 && args[1].matches("[A-Za-z0-9_]{1,16}")){
            String id=args[1];
            switch(args[0].toLowerCase(Locale.ROOT)){
                case "create":
                    if(!(sender instanceof Player p)){sender.sendMessage(prefix+"Run in game.");return true;}
                    if(characters().contains(id)){sender.sendMessage(prefix+"Already exists.");return true;}
                    characters().set(id+".location",p.getLocation());characters().set(id+".enabled",true);break;
                case "remove":
                    characters().set(id,null);break;
                case "show": case "hide":
                    if(!characters().contains(id)){sender.sendMessage(prefix+"Unknown NPC.");return true;}
                    characters().set(id+".enabled",args[0].equalsIgnoreCase("show"));break;
                default: sender.sendMessage(prefix+"/fp create|remove|show|hide <name>");return true;
            }
            saveConfig();refresh();sender.sendMessage(prefix+"NPC settings saved.");return true;
        }
        sender.sendMessage(prefix+"/fp, /fp list, /fp create|remove|show|hide <name>");return true;
    }
}

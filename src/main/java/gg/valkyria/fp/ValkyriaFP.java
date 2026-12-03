package gg.valkyria.fp;

import java.util.*;
import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.inventory.*;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;

public final class ValkyriaFP extends JavaPlugin implements Listener {
    private final Map<String,NativeActor> actors = new HashMap<>();
    private final Map<String,UUID> editors = new HashMap<>();
    private final String prefix = "§5§lValkyria §8>> §r";
    private boolean ready;
    private final Set<UUID> viewers=new HashSet<>();
    private NativeRenderer renderer;
    @Override public void onEnable() {
        saveDefaultConfig();
        renderer=new NativeRenderer(this);
        getServer().getPluginManager().registerEvents(this,this);
        Bukkit.getScheduler().runTaskLater(this,()->{
            ready=true;
            refresh();
            Bukkit.getScheduler().runTaskTimer(this,this::refresh,100L,100L);
        },20L);
    }
    @Override public void onDisable(){
        for(Player p:Bukkit.getOnlinePlayers())
            if(p.getOpenInventory().getTopInventory().getHolder() instanceof Menu)p.closeInventory();
        actors.values().forEach(renderer::destroy);
        actors.clear();
        ready=false;
        viewers.clear();
    }
    private ConfigurationSection chars(){
        ConfigurationSection s=getConfig().getConfigurationSection("characters");
        return s==null?getConfig().createSection("characters"):s;
    }
    private String field(String id,String key,String def){return chars().getString(id+"."+key,def);}
    private String color(String s){return ChatColor.translateAlternateColorCodes('&',s);}
    private String display(String id){
        return color(field(id,"rank","")+"&r "+field(id,"name",id)+" &r"+field(id,"tag",""));
    }
    private void removeActor(String id){NativeActor n=actors.remove(id);if(n!=null)renderer.destroy(n);}
    private void refresh(){
        if(!ready)return;
        for(String id:new ArrayList<>(actors.keySet()))
            if(!chars().getBoolean(id+".enabled"))removeActor(id);
        for(String id:chars().getKeys(false)){
            if(!chars().getBoolean(id+".enabled"))continue;
            Location loc=chars().getLocation(id+".location");
            if(loc==null||loc.getWorld()==null)continue;
            NativeActor actor=actors.get(id);
            if(actor==null){
                try{
                    ItemStack[] gear=new ItemStack[6];
                    for(int i=0;i<6;i++)gear[i]=item(id,36+i);
                    actor=renderer.create(id,field(id,"name",id),display(id),loc,gear);
                    actors.put(id,actor);
                }catch(Exception ex){renderer.report(ex);continue;}
            }
            renderer.sync(actor,viewers);
        }
    }
    private ItemStack item(String id,int i){
        ItemStack s=chars().getItemStack(id+".inventory."+i);
        return s==null?null:s.clone();
    }
    private void changed(String id){
        saveConfig();removeActor(id);refresh();
    }
    private static final class Menu implements InventoryHolder{
        Inventory inv;
        final String id,kind;
        final Map<Integer,String> choices=new HashMap<>();
        Menu(String kind,String id){this.kind=kind;this.id=id;}
        public Inventory getInventory(){return inv;}
    }
    private ItemStack icon(Material m,String name,String... lore){
        ItemStack s=new ItemStack(m);ItemMeta meta=s.getItemMeta();
        meta.setDisplayName(name);meta.setLore(Arrays.asList(lore));s.setItemMeta(meta);return s;
    }
    private void list(Player p){
        Menu h=new Menu("list",null);h.inv=Bukkit.createInventory(h,54,"ValkyriaFP | Characters");
        int i=0;
        for(String id:chars().getKeys(false)){
            if(i==54)break;
            h.choices.put(i,id);
            h.inv.setItem(i++,icon(Material.PLAYER_HEAD,display(id),"§7ID: "+id,"§7Click to edit"));
        }
        p.openInventory(h.inv);
    }
    private void edit(Player p,String id){
        if(!chars().contains(id))return;
        Menu h=new Menu("edit",id);h.inv=Bukkit.createInventory(h,27,"ValkyriaFP | "+id);
        h.inv.setItem(10,icon(Material.NAME_TAG,"§eName: "+field(id,"name",id),"§7/fp name "+id+" <username>"));
        h.inv.setItem(11,icon(Material.GOLD_INGOT,"§eRank: "+color(field(id,"rank","")),"§7/fp rank "+id+" <prefix>"));
        h.inv.setItem(12,icon(Material.PAPER,"§eTag: "+color(field(id,"tag","")),"§7/fp tag "+id+" <tag>"));
        h.inv.setItem(13,icon(Material.CHEST,"§eInventory & equipment","§7Click to edit"));
        h.inv.setItem(14,icon(chars().getBoolean(id+".enabled")?Material.LIME_DYE:Material.GRAY_DYE,"§eToggle visibility"));
        h.inv.setItem(15,icon(Material.COMPASS,"§eMove here"));
        h.inv.setItem(22,icon(Material.ARROW,"§eBack"));
        p.openInventory(h.inv);
    }
    private void inventory(Player p,String id){
        if(editors.containsKey(id)){p.sendMessage(prefix+"Inventory already being edited.");return;}
        Menu h=new Menu("inventory",id);h.inv=Bukkit.createInventory(h,54,"ValkyriaFP | Inventory");
        for(int i=0;i<42;i++)h.inv.setItem(i,item(id,i));
        String[] labels={"Helmet","Chestplate","Leggings","Boots","Main hand","Off hand"};
        for(int i=0;i<6;i++)h.inv.setItem(45+i,icon(Material.GRAY_STAINED_GLASS_PANE,"§7"+labels[i],"§7Equipment slot "+(37+i)));
        h.inv.setItem(53,icon(Material.ARROW,"§eSave & back"));
        editors.put(id,p.getUniqueId());p.openInventory(h.inv);
    }
    @EventHandler public void click(InventoryClickEvent e){
        if(!(e.getView().getTopInventory().getHolder() instanceof Menu h))return;
        e.setCancelled(true);
        if(!(e.getWhoClicked() instanceof Player p)||!p.hasPermission("valkyriafp.admin"))return;
        int s=e.getRawSlot();
        if(h.kind.equals("inventory")){
            if(!p.getUniqueId().equals(editors.get(h.id)))return;
            if(s==53){p.closeInventory();Bukkit.getScheduler().runTask(this,()->edit(p,h.id));return;}
            // Copy templates only. Never transfer or create items in a real player's inventory.
            if(s>=0&&s<42&&e.getClick().isRightClick()){h.inv.setItem(s,null);return;}
            if(s>=0&&s<42&&e.getClick().isLeftClick()){
                ItemStack source=p.getInventory().getItemInMainHand();
                h.inv.setItem(s,source.getType().isAir()?null:source.clone());
            }
            return;
        }
        if(s<0||s>=h.inv.getSize())return;
        if(h.kind.equals("list")){
            String id=h.choices.get(s);
            if(id!=null)Bukkit.getScheduler().runTask(this,()->edit(p,id));
            return;
        }
        if(!chars().contains(h.id))return;
        switch(s){
            case 10,11,12:
                p.closeInventory();
                p.sendMessage(prefix+"/fp "+(s==10?"name":s==11?"rank":"tag")+" "+h.id+" <value>");break;
            case 13:
                Bukkit.getScheduler().runTask(this,()->inventory(p,h.id));break;
            case 14:
                chars().set(h.id+".enabled",!chars().getBoolean(h.id+".enabled"));
                changed(h.id);Bukkit.getScheduler().runTask(this,()->edit(p,h.id));break;
            case 15:
                chars().set(h.id+".location",p.getLocation());changed(h.id);p.sendMessage(prefix+"Location updated.");break;
            case 22:
                Bukkit.getScheduler().runTask(this,()->list(p));break;
            default:break;
        }
    }
    @EventHandler public void close(InventoryCloseEvent e){
        if(!(e.getInventory().getHolder() instanceof Menu h)||!h.kind.equals("inventory"))return;
        if(!e.getPlayer().getUniqueId().equals(editors.get(h.id)))return;
        editors.remove(h.id);
        if(!chars().contains(h.id))return;
        for(int i=0;i<42;i++)chars().set(h.id+".inventory."+i,h.inv.getItem(i));
        if(isEnabled())changed(h.id);else saveConfig();
    }
    @EventHandler public void drag(InventoryDragEvent e){
        if(e.getView().getTopInventory().getHolder() instanceof Menu)e.setCancelled(true);
    }
    @Override public boolean onCommand(CommandSender s,Command c,String label,String[] a){
        if(!s.hasPermission("valkyriafp.admin"))return true;
        if(a.length==0&&s instanceof Player p){list(p);return true;}
        if(a.length==1&&a[0].equalsIgnoreCase("film")&&s instanceof Player p){
            if(!viewers.add(p.getUniqueId()))viewers.remove(p.getUniqueId());
            p.sendMessage(prefix+"Cinematic preview "+(viewers.contains(p.getUniqueId())?"enabled":"disabled"));refresh();return true;
        }
        if(a.length==1&&a[0].equalsIgnoreCase("list")){s.sendMessage(prefix+String.join(", ",chars().getKeys(false)));return true;}
        if(a.length>=2&&a[1].matches("[A-Za-z0-9_]{1,16}")){
            String id=a[1],op=a[0].toLowerCase(Locale.ROOT);
            if(op.equals("create")){
                if(!(s instanceof Player p)||chars().contains(id)){s.sendMessage(prefix+"Use in game with a new ID.");return true;}
                chars().set(id+".location",p.getLocation());chars().set(id+".enabled",true);chars().set(id+".name",id);
            }else{
                if(!chars().contains(id)){s.sendMessage(prefix+"Unknown NPC.");return true;}
                if(editors.containsKey(id)){s.sendMessage(prefix+"Close the inventory editor first.");return true;}
                switch(op){
                    case "swing":if(actors.containsKey(id))renderer.swing(actors.get(id));return true;
                    case "edit":if(s instanceof Player p)edit(p,id);return true;
                    case "inventory":if(s instanceof Player p)inventory(p,id);return true;
                    case "remove":chars().set(id,null);break;
                    case "show","hide":chars().set(id+".enabled",op.equals("show"));break;
                    case "move":if(s instanceof Player p)chars().set(id+".location",p.getLocation());else return true;break;
                    case "name","rank","tag":
                        if(a.length<3){s.sendMessage(prefix+"Supply a value; use none to clear rank/tag.");return true;}
                        String v=String.join(" ",Arrays.copyOfRange(a,2,a.length));
                        if(op.equals("name")&&!v.matches("[A-Za-z0-9_]{1,16}")){s.sendMessage(prefix+"Invalid username.");return true;}
                        if(v.length()>64){s.sendMessage(prefix+"Value too long.");return true;}
                        chars().set(id+"."+op,!op.equals("name")&&v.equalsIgnoreCase("none")?"":v);break;
                    default:s.sendMessage(prefix+"Unknown command.");return true;
                }
            }
            changed(id);s.sendMessage(prefix+"Character saved.");return true;
        }
        s.sendMessage(prefix+"/fp film (toggle private preview), /fp swing <id>; /fp create|edit|inventory|remove|show|hide|move <id>; /fp name|rank|tag <id> <value>");return true;
    }
}

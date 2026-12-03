package gg.valkyria.fp;

import java.lang.reflect.*;
import java.util.*;
import java.util.logging.Level;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

/** Packet-only cinematic actors, never registered with the server player list.
 * Mojang-mapped runtime adapter. Fail closed on an unsupported server layout.
 */
final class NativeRenderer {
 private final JavaPlugin plugin;
 private boolean reported;
 NativeRenderer(JavaPlugin plugin){this.plugin=plugin;}
 void report(Exception ex){if(!reported){reported=true;plugin.getLogger().log(Level.WARNING,"Native cinematic renderer unavailable on this server; actor settings retained.",ex);}}
 private static Class<?> type(String n)throws ClassNotFoundException{return Class.forName(n);}
 private static boolean matches(Class<?> c,Object a){
  if(a==null)return !c.isPrimitive();
  if(c.isPrimitive())c=Map.of(boolean.class,Boolean.class,int.class,Integer.class,long.class,Long.class,float.class,Float.class,double.class,Double.class,byte.class,Byte.class,short.class,Short.class,char.class,Character.class).get(c);
  return c.isInstance(a);
 }
 private static boolean matches(Class<?>[] types,Object[] args){
  if(types.length!=args.length)return false;
  for(int i=0;i<types.length;i++)if(!matches(types[i],args[i]))return false;
  return true;
 }
 private static Object construct(Class<?> c,Object...args)throws ReflectiveOperationException{
  for(Constructor<?> x:c.getDeclaredConstructors())if(matches(x.getParameterTypes(),args)){x.setAccessible(true);return x.newInstance(args);}
  throw new NoSuchMethodException(c.getName()+" constructor");
 }
 private static Object call(Object target,String name,Object...args)throws ReflectiveOperationException{
  Class<?> c=target instanceof Class<?> k?k:target.getClass();
  for(Method m:c.getMethods())if(m.getName().equals(name)&&matches(m.getParameterTypes(),args)&&(!(target instanceof Class<?>)||Modifier.isStatic(m.getModifiers()))){
   return m.invoke(target instanceof Class<?>?null:target,args);
  }
  throw new NoSuchMethodException(c.getName()+"."+name);
 }
 private static Object field(Object target,String name)throws ReflectiveOperationException{
  for(Class<?> c=target.getClass();c!=null;c=c.getSuperclass()){
   try{Field f=c.getDeclaredField(name);f.setAccessible(true);return f.get(target);}catch(NoSuchFieldException ignored){}
  }
  throw new NoSuchFieldException(name);
 }
 private static Object packet(String n,Object...args)throws ReflectiveOperationException{return construct(type("net.minecraft.network.protocol.game."+n),args);}
 private static Object enumValue(String n,String value)throws ReflectiveOperationException{
  return type(n).getField(value).get(null);
 }
 private void send(Player p,Object packet)throws ReflectiveOperationException{
  Object connection=field(call(p,"getHandle"),"connection");
  call(connection,"send",packet);
 }
 NativeActor create(String id,String name,String display,Location loc,ItemStack[] gear)throws ReflectiveOperationException{
  UUID uuid=UUID.nameUUIDFromBytes(("valkyria-cinematic:"+id).getBytes(java.nio.charset.StandardCharsets.UTF_8));
  Object server=call(Bukkit.getServer(),"getServer");
  Object world=call(loc.getWorld(),"getHandle");
  Object profile=construct(type("com.mojang.authlib.GameProfile"),uuid,name);
  Object info=call(type("net.minecraft.server.level.ClientInformation"),"createDefault");
  Object actor=construct(type("net.minecraft.server.level.ServerPlayer"),server,world,profile,info);
  call(actor,"setPos",loc.getX(),loc.getY(),loc.getZ());
  call(actor,"setYRot",loc.getYaw());
  call(actor,"setXRot",loc.getPitch());
  int eid=(Integer)call(actor,"getId");
  return new NativeActor(uuid,actor,eid,display,loc,gear);
 }
 private Object infoPacket(NativeActor a)throws ReflectiveOperationException{
  // Construct an explicit unlisted profile entry, avoiding a real connection or player registration.
  Class<?> action=type("net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket$Action");
  Class<?> entry=type("net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket$Entry");
  Object profile=call(a.handle,"getGameProfile");
  Object component=call(type("net.minecraft.network.chat.Component"),"literal",a.display);
  Object game=enumValue("net.minecraft.world.level.GameType","SURVIVAL");
  Object value=null;
  for(Constructor<?> c:entry.getDeclaredConstructors()){
   Class<?>[] ts=c.getParameterTypes();Object[] args=new Object[ts.length];boolean ok=true;
   for(int i=0;i<ts.length;i++){
    Class<?> t=ts[i];
    if(t==UUID.class)args[i]=a.uuid;
    else if(t.isInstance(profile))args[i]=profile;
    else if(t==boolean.class)args[i]=false;
    else if(t==int.class)args[i]=0;
    else if(t.isInstance(game))args[i]=game;
    else if(t.isInstance(component))args[i]=component;
    else if(!t.isPrimitive())args[i]=null;
    else{ok=false;break;}
   }
   if(ok){c.setAccessible(true);value=c.newInstance(args);break;}
  }
  if(value==null)throw new NoSuchMethodException("Player info entry");
  @SuppressWarnings({"rawtypes","unchecked"}) EnumSet actions=EnumSet.noneOf((Class)action);
  for(String n:List.of("ADD_PLAYER","UPDATE_LISTED","UPDATE_GAME_MODE","UPDATE_DISPLAY_NAME"))actions.add((Enum)enumValue(action.getName(),n));
  Class<?> cls=type("net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket");
  for(Constructor<?> c:cls.getDeclaredConstructors()){
   Class<?>[] ts=c.getParameterTypes();
   if(ts.length==2&&ts[0]==EnumSet.class&&List.class.isAssignableFrom(ts[1])){
    c.setAccessible(true);return c.newInstance(actions,List.of(value));
   }
  }
  throw new NoSuchMethodException("Player info packet entry constructor");
 }
 private Object spawnPacket(NativeActor a)throws ReflectiveOperationException{
  Location l=a.location;
  Object entityType=type("net.minecraft.world.entity.EntityType").getField("PLAYER").get(null);
  Object zero=type("net.minecraft.world.phys.Vec3").getField("ZERO").get(null);
  return packet("ClientboundAddEntityPacket",a.entityId,a.uuid,l.getX(),l.getY(),l.getZ(),l.getPitch(),l.getYaw(),entityType,0,zero,(double)l.getYaw());
 }
 private void equip(Player p,NativeActor a)throws ReflectiveOperationException{
  String[] names={"HEAD","CHEST","LEGS","FEET","MAINHAND","OFFHAND"};
  String craft=Bukkit.getServer().getClass().getPackageName();
  Class<?> stack=type(craft+".inventory.CraftItemStack");
  List<Object> pairs=new ArrayList<>();
  for(int i=0;i<names.length;i++){
   Object slot=enumValue("net.minecraft.world.entity.EquipmentSlot",names[i]);
   Object item=call(stack,"asNMSCopy",a.gear[i]==null?new ItemStack(Material.AIR):a.gear[i]);
   pairs.add(call(type("com.mojang.datafixers.util.Pair"),"of",slot,item));
  }
  send(p,packet("ClientboundSetEquipmentPacket",a.entityId,pairs));
 }
 private void show(Player p,NativeActor a)throws ReflectiveOperationException{
  Object info=infoPacket(a),spawn=spawnPacket(a);
  send(p,info);send(p,spawn);equip(p,a);
 }
 private void hide(Player p,NativeActor a){
  try{send(p,packet("ClientboundRemoveEntitiesPacket",(Object)new int[]{a.entityId}));send(p,packet("ClientboundPlayerInfoRemovePacket",List.of(a.uuid)));}catch(Exception e){report(e);}
 }
 void sync(NativeActor a,Set<UUID> viewers){
  for(UUID id:new HashSet<>(a.visible)){
   Player p=Bukkit.getPlayer(id);
   if(p==null||!eligible(p,a,viewers)){if(p!=null)hide(p,a);a.visible.remove(id);}
  }
  for(UUID id:viewers){
   Player p=Bukkit.getPlayer(id);
   if(p==null||a.visible.contains(id)||!eligible(p,a,viewers))continue;
   try{show(p,a);a.visible.add(id);}catch(Exception e){hide(p,a);report(e);}
  }
 }
 private boolean eligible(Player p,NativeActor a,Set<UUID> viewers){
  return viewers.contains(p.getUniqueId())&&p.hasPermission("valkyriafp.admin")&&p.getWorld().equals(a.location.getWorld())&&p.getLocation().distanceSquared(a.location)<=96*96;
 }
 void destroy(NativeActor a){
  for(UUID id:a.visible){Player p=Bukkit.getPlayer(id);if(p!=null)hide(p,a);}
  a.visible.clear();
 }
 void swing(NativeActor a){
  for(UUID id:a.visible){Player p=Bukkit.getPlayer(id);if(p!=null)try{send(p,packet("ClientboundAnimatePacket",a.handle,0));}catch(Exception e){report(e);}}
 }
}

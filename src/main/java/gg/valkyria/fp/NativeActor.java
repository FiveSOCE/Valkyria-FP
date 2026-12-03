package gg.valkyria.fp;
import java.util.*;
import org.bukkit.Location;
import org.bukkit.inventory.ItemStack;
final class NativeActor {
 final UUID uuid;
 final Object handle;
 final int entityId;
 final String display;
 final Location location;
 final ItemStack[] gear;
 final Set<UUID> visible=new HashSet<>();
 NativeActor(UUID uuid,Object handle,int entityId,String display,Location location,ItemStack[] gear){
  this.uuid=uuid;this.handle=handle;this.entityId=entityId;this.display=display;this.location=location.clone();this.gear=gear;
 }
}

package id.zodiacritual;

import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.*;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;
import java.util.*;

public final class ZodiacRitualPlugin extends JavaPlugin implements CommandExecutor {
    private final Map<UUID, Location> cinematicReturn = new HashMap<>();
    private final Map<UUID, Float> cinematicWalkSpeed = new HashMap<>();
    private final Map<UUID, Boolean> cinematicAllowFlight = new HashMap<>();
    private NamespacedKey artifactKey, resultKey;
    private Location center;
    private boolean running;
    private BukkitRunnable task;
    private final LinkedHashMap<String, Material> materials = new LinkedHashMap<>();
    private final Map<String,String> names = Map.of("astral","Astral Shard","celestial","Celestial Core","tidal","Tidal Constellation","void","Void Echo");
    private final Map<String,String> powers = Map.of("astral","Energi Astral","celestial","Inti Kosmik","tidal","Arus Bintang","void","Resonansi Kehampaan");

    @Override public void onEnable() {
        artifactKey = new NamespacedKey(this,"artifact");
        resultKey = new NamespacedKey(this,"astral_dominion");
        materials.put("astral",Material.AMETHYST_SHARD);
        materials.put("celestial",Material.NETHER_STAR);
        materials.put("tidal",Material.PRISMARINE_CRYSTALS);
        materials.put("void",Material.ECHO_SHARD);
        saveDefaultConfig();
        Objects.requireNonNull(getCommand("zodiac")).setExecutor(this);
    }
    @Override public void onDisable() { if(task != null) task.cancel(); }
    private void tell(CommandSender s,String m){ s.sendMessage(ChatColor.translateAlternateColorCodes('&',"&8[&bZodiac&8] &r"+m)); }
    private boolean op(CommandSender s){ if(s.isOp()) return true; tell(s,"&cHanya OP yang dapat menggunakan command ini."); return false; }

    private ItemStack artifact(String id) {
        Material mat=materials.get(id); if(mat==null)return null;
        ItemStack item=new ItemStack(mat); ItemMeta meta=item.getItemMeta();
        meta.setDisplayName(ChatColor.AQUA.toString()+ChatColor.BOLD+"✦ "+names.get(id));
        meta.setLore(List.of(ChatColor.GRAY+"Artefak Konstelasi",ChatColor.WHITE+"Kekuatan: "+ChatColor.LIGHT_PURPLE+powers.get(id),ChatColor.DARK_GRAY+"Salah satu dari empat kekuatan bintang."));
        meta.getPersistentDataContainer().set(artifactKey,PersistentDataType.STRING,id);
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES); item.setItemMeta(meta); return item;
    }
    private ItemStack result() {
        ItemStack item=new ItemStack(Material.NETHER_STAR); ItemMeta meta=item.getItemMeta();
        meta.setDisplayName(ChatColor.LIGHT_PURPLE.toString()+ChatColor.BOLD+"✦ ASTRAL DOMINION ✦");
        meta.setLore(List.of(ChatColor.DARK_PURPLE+"The Heart of Twelve Constellations",ChatColor.GRAY+"Empat kekuatan telah menjadi satu.",ChatColor.GRAY+"Inti dari dua belas konstelasi.",ChatColor.DARK_GRAY+"Artefak legendaris hasil ritual Zodiac."));
        meta.getPersistentDataContainer().set(resultKey,PersistentDataType.BYTE,(byte)1);
        meta.addEnchant(Enchantment.DURABILITY,1,true); meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        item.setItemMeta(meta); return item;
    }
    private String held(Player p) {
        ItemStack i=p.getInventory().getItemInMainHand();
        return i.hasItemMeta()?i.getItemMeta().getPersistentDataContainer().get(artifactKey,PersistentDataType.STRING):null;
    }
    private List<Player> viewers() {
        if (center == null || center.getWorld() == null) return List.of();
        double r = getConfig().getDouble("ritual.viewer-radius", 30.0);
        double r2 = r * r;
        List<Player> result = new ArrayList<>();
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.getWorld().equals(center.getWorld()) && p.getLocation().distanceSquared(center) <= r2) result.add(p);
        }
        return result;
    }
    private void showOnlyToViewers(Entity entity) {
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.getWorld().equals(entity.getWorld()) && center != null
                    && p.getLocation().distanceSquared(center) <= Math.pow(getConfig().getDouble("ritual.viewer-radius", 30.0), 2)) {
                p.showEntity(this, entity);
            } else {
                p.hideEntity(this, entity);
            }
        }
    }
    private void particles(Location loc, Particle particle, int count, double ox, double oy, double oz, double extra) {
        for (Player p : viewers()) p.spawnParticle(particle, loc, count, ox, oy, oz, extra);
    }
    private void sound(Location loc, Sound sound, float volume, float pitch) {
        for (Player p : viewers()) p.playSound(loc, sound, volume, pitch);
    }
    private void title(String title, String subtitle, int fadeIn, int stay, int fadeOut) {
        for (Player p : viewers()) p.sendTitle(title, subtitle, fadeIn, stay, fadeOut);
    }
    private List<Player> participants() {
        if(center==null)return List.of();
        Map<String,Player> found=new HashMap<>(); double r=getConfig().getDouble("ritual.radius",8);
        for(Player p:Bukkit.getOnlinePlayers()) if(p.getWorld().equals(center.getWorld()) && p.getLocation().distanceSquared(center)<=r*r) {
            String id=held(p); if(id!=null && materials.containsKey(id)) found.putIfAbsent(id,p);
        }
        if(found.size()!=4)return List.of();
        return List.of(found.get("astral"),found.get("celestial"),found.get("tidal"),found.get("void"));
    }
    @Override public boolean onCommand(CommandSender s,Command c,String label,String[] a) {
        if(!op(s))return true;
        if(a.length==0){tell(s,"&e/zodiac give <player> <astral|celestial|tidal|void|all>");tell(s,"&e/zodiac setcenter | start | cancel | reload");return true;}
        switch(a[0].toLowerCase(Locale.ROOT)){
            case "give" -> {
                if(a.length<3){tell(s,"&c/zodiac give <player> <artefak|all>");break;}
                Player p=Bukkit.getPlayerExact(a[1]); if(p==null){tell(s,"&cPemain tidak ditemukan.");break;}
                if(a[2].equalsIgnoreCase("all")) materials.keySet().forEach(id->p.getInventory().addItem(artifact(id)));
                else {ItemStack i=artifact(a[2].toLowerCase(Locale.ROOT));if(i==null){tell(s,"&cNama artefak salah.");break;}p.getInventory().addItem(i);}
                tell(s,"&aArtefak diberikan kepada "+p.getName()+".");
            }
            case "setcenter" -> {
                if(!(s instanceof Player p)){tell(s,"&cJalankan command ini di dalam game.");break;}
                center=p.getLocation().getBlock().getLocation().add(.5,0,.5);tell(s,"&aPusat ritual disimpan.");
            }
            case "start" -> {
                if(running){tell(s,"&cRitual sedang berjalan.");break;}
                List<Player> ps=participants();
                if(ps.size()!=4){tell(s,"&cButuh 4 pemain berbeda dalam radius ritual, masing-masing memegang artefak berbeda.");break;}
                begin(ps);tell(s,"&dRitual Zodiac dimulai.");
            }
            case "cancel" -> {if(!running){tell(s,"&cTidak ada ritual berjalan.");break;}stop();tell(s,"&cRitual dibatalkan.");}
            case "reload" -> {reloadConfig();tell(s,"&aConfig dimuat ulang.");}
            default -> tell(s,"&cCommand tidak dikenal.");
        }
        return true;
    }
    private void begin(List<Player> ps) {
        running=true;
        List<Player> sceneViewers = viewers();
        Map<UUID, Location> returns = new HashMap<>();
        Location cam = center.clone().add(0, 5, -9);
        if (!cam.getBlock().isPassable() || !cam.clone().add(0,1,0).getBlock().isPassable()) cam = center.clone().add(0,3,0);
        Vector look = center.toVector().subtract(cam.toVector()).normalize();
        cam.setYaw((float)Math.toDegrees(Math.atan2(-look.getX(), look.getZ())));
        cam.setPitch((float)-Math.toDegrees(Math.asin(look.getY())));
        final Location cameraLoc = cam.clone();
        for (Player viewer : sceneViewers) {
            returns.put(viewer.getUniqueId(), viewer.getLocation().clone());
            cinematicReturn.put(viewer.getUniqueId(), viewer.getLocation().clone());
            cinematicWalkSpeed.put(viewer.getUniqueId(), viewer.getWalkSpeed());
            cinematicAllowFlight.put(viewer.getUniqueId(), viewer.getAllowFlight());
            viewer.setWalkSpeed(0f);
            viewer.setAllowFlight(true);
            viewer.setFlying(true);
            viewer.teleport(cameraLoc);
            viewer.sendTitle("§b✦ ZODIAC ✦", "§7A celestial vision unfolds...", 10, 80, 15);
            viewer.playSound(cameraLoc, Sound.BLOCK_BEACON_ACTIVATE, 1f, 0.7f);
        }
        new BukkitRunnable() {
            int tick = 0;
            public void run() {
                if (!running) { restoreCinematic(returns); cancel(); return; }
                for (Player viewer : sceneViewers) if (viewer.isOnline()) {
                    viewer.teleport(cameraLoc);
                    viewer.spawnParticle(Particle.END_ROD, center.clone().add(0,1.2,0), 12, 1.1,1.1,1.1,0.02);
                    viewer.spawnParticle(Particle.PORTAL, center.clone().add(0,1.2,0), 18, 1.3,1.3,1.3,0.12);
                    if (tick % 20 == 0) viewer.playSound(center, Sound.BLOCK_AMETHYST_BLOCK_CHIME, .8f, 1f + tick * .01f);
                }
                tick++;
                if (tick >= 120) {
                    restoreCinematic(returns);
                    cancel();
                    beginRitualSequence(ps);
                }
            }
        }.runTaskTimer(this, 0L, 1L);
    }

    private void restoreCinematic(Map<UUID, Location> returns) {
        for (Map.Entry<UUID, Location> entry : returns.entrySet()) {
            Player p = Bukkit.getPlayer(entry.getKey());
            if (p == null || !p.isOnline()) continue;
            p.teleport(entry.getValue());
            p.setFlying(false);
            p.setAllowFlight(Boolean.TRUE.equals(cinematicAllowFlight.remove(p.getUniqueId())));
            Float speed = cinematicWalkSpeed.remove(p.getUniqueId());
            if (speed != null) p.setWalkSpeed(speed);
            cinematicReturn.remove(p.getUniqueId());
            p.resetTitle();
        }
    }

    private void beginRitualSequence(List<Player> ps) {
        title("§b§lZODIAC", "§7The stars are awakening...", 10, 60, 15);
        sound(center, Sound.BLOCK_BEACON_ACTIVATE, .8f, .7f);
        int intro=Math.max(1,getConfig().getInt("ritual.intro-seconds",4))*20;
        // Minimal 4 x 1-second movement window so each artifact gets its own moment.
        int flight=Math.max(80,Math.max(1,getConfig().getInt("ritual.flight-seconds",3))*20);
        int spin=Math.max(1,getConfig().getInt("ritual.spin-seconds",5))*20;
        int finale=Math.max(1,getConfig().getInt("ritual.finale-seconds",3))*20;
        List<Item> orbs=new ArrayList<>();
        // Keep nearby viewers in a shared cinematic viewpoint while each holder presents an artifact.
        List<Player> sceneViewers=viewers();
        // Keep the four artifact holders in place so the camera can actually show them.
        sceneViewers.removeAll(ps);
        Map<UUID,Location> sceneReturns=new HashMap<>();
        Map<UUID,Location> holderOrigins=new HashMap<>();
        for(Player holder:ps) holderOrigins.put(holder.getUniqueId(),holder.getLocation().clone());
        for(Player viewer:sceneViewers){
            sceneReturns.put(viewer.getUniqueId(),viewer.getLocation().clone());
            cinematicReturn.put(viewer.getUniqueId(),viewer.getLocation().clone());
            cinematicWalkSpeed.put(viewer.getUniqueId(),viewer.getWalkSpeed());
            cinematicAllowFlight.put(viewer.getUniqueId(),viewer.getAllowFlight());
            viewer.setWalkSpeed(0f); viewer.setAllowFlight(true); viewer.setFlying(true);
        }
        final int perArtifact=Math.max(20,flight/4);
        final List<String> artifactIds=List.of("astral","celestial","tidal","void");
        task=new BukkitRunnable(){int tick=0;int total=intro+flight+spin+finale;
            public void run(){
                if(tick>=total){
                    orbs.forEach(Entity::remove);
                    if(getConfig().getBoolean("ritual.result-drop",true)){ Item reward=center.getWorld().dropItemNaturally(center.clone().add(0,1,0),result()); showOnlyToViewers(reward); }
                    title("§d§lASTRAL DOMINION", "§5The Heart of Twelve Constellations", 10, 80, 20);
                    sound(center, Sound.UI_TOAST_CHALLENGE_COMPLETE, 1, .8f);
                    stop();return;
                }
                Location target=center.clone().add(0,1.1,0);
                particles(target, Particle.END_ROD, 5, .25, .2, .25, .02);
                if(tick<intro){
                    ps.forEach(p->{line(p.getLocation().add(0,1,0),target,Particle.END_ROD,22);if(tick%20==0)sound(center,Sound.BLOCK_BEACON_AMBIENT,.7f,.7f);});
                    if(tick%20==0)title("§b✦", "§7Four stars answer the call", 0, 25, 5);
                }else if(tick<intro+flight){
                    int elapsed=tick-intro;
                    int index=Math.min(3,elapsed/perArtifact);
                    int stageTick=elapsed%perArtifact;
                    Player holder=ps.get(index);
                    // Use the holder's saved position because nearby viewers are moved to the shared camera.
                    Location holderLoc=holderOrigins.get(holder.getUniqueId()).clone();
                    Location camera=holderLoc.clone().add(holderLoc.getDirection().multiply(-4)).add(0,1.7,0);
                    camera.setDirection(holderLoc.clone().add(0,1.62,0).toVector().subtract(camera.toVector()));
                    for(Player viewer:sceneViewers) if(viewer.isOnline()) viewer.teleport(camera);
                    if(stageTick==0){
                        Item orb=center.getWorld().dropItem(holderLoc.clone().add(0,1,0),artifact(artifactIds.get(index)));
                        orb.setGravity(false); orb.setPickupDelay(Integer.MAX_VALUE); orb.setVelocity(new Vector(0,0,0));
                        orbs.add(orb); showOnlyToViewers(orb);
                        ItemStack hand=holder.getInventory().getItemInMainHand();
                        if(hand.getAmount()>0) hand.setAmount(hand.getAmount()-1);
                        title("§b✦ "+holder.getName(), "§7Offering "+names.get(artifactIds.get(index)), 5, 25, 10);
                        sound(holderLoc,Sound.BLOCK_AMETHYST_BLOCK_CHIME,1f,1.1f);
                    }
                    Item moving=orbs.get(index);
                    Vector delta=target.toVector().subtract(moving.getLocation().toVector());
                    double distance=delta.length();
                    if(distance>0.12){
                        // Smooth steering: velocity is updated, not teleporting the item every tick.
                        double speed=Math.min(0.48,Math.max(0.08,distance*0.16));
                        moving.setVelocity(delta.normalize().multiply(speed));
                    }else{
                        moving.setVelocity(new Vector(0,0,0));
                        moving.teleport(target);
                    }
                    showOnlyToViewers(moving);
                    line(holderLoc.clone().add(0,1,0),target,Particle.END_ROD,12);
                    particles(moving.getLocation(),Particle.END_ROD,3,.08,.08,.08,.01);
                }else if(tick<intro+flight+spin){
                    double prog=(tick-intro-flight)/(double)spin;
                    for(int i=0;i<orbs.size();i++){
                        double angle=tick*(.35+prog*1.4)+Math.PI*2*i/4;
                        Location pos=center.clone().add(Math.cos(angle)*(1.5-prog),1.1+Math.sin(angle*2)*.25,Math.sin(angle)*(1.5-prog));
                        orbs.get(i).teleport(pos);showOnlyToViewers(orbs.get(i));particles(pos,Particle.END_ROD,3,.06,.06,.06,.01);
                    }
                    if(tick%5==0)sound(center,Sound.BLOCK_BEACON_POWER_SELECT,.7f,1+(float)prog);
                }else{
                    double prog=(tick-intro-flight-spin)/(double)finale;
                    orbs.forEach(o->{o.teleport(target);showOnlyToViewers(o);});
                    particles(target,Particle.FIREWORKS_SPARK,14,.5*(1-prog),.5*(1-prog),.5*(1-prog),.03);
                    if(tick%10==0)sound(center,Sound.ENTITY_WARDEN_HEARTBEAT,.6f,1.3f);
                }
                tick++;
            }};
        task.runTaskTimer(this,0,1);
    }
    private void line(Location a,Location b,Particle particle,int points){
        Vector d=b.toVector().subtract(a.toVector());
        for(int i=0;i<=points;i++)particles(a.clone().add(d.clone().multiply(i/(double)points)),particle,1,0,0,0,0);
    }
    private void stop(){
        if(task!=null){task.cancel();task=null;}
        for (UUID id : new HashSet<>(cinematicReturn.keySet())) {
            Player p = Bukkit.getPlayer(id);
            Location back = cinematicReturn.get(id);
            if (p != null && p.isOnline() && back != null) {
                p.teleport(back);
                p.setFlying(false);
                p.setAllowFlight(Boolean.TRUE.equals(cinematicAllowFlight.remove(id)));
                Float speed = cinematicWalkSpeed.remove(id);
                if (speed != null) p.setWalkSpeed(speed);
                p.resetTitle();
            }
        }
        cinematicReturn.clear(); cinematicAllowFlight.clear(); cinematicWalkSpeed.clear();
        running=false;
    }
}

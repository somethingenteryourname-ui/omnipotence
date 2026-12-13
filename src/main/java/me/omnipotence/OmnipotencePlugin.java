package me.omnipotence;

import me.omnipotence.power.PowerManager;
import me.omnipotence.power.PowerMenu;
import me.omnipotence.power.PowerRegistry;
import me.omnipotence.power.Telekinesis;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class OmnipotencePlugin extends JavaPlugin {

    private static OmnipotencePlugin instance;

    private Keys keys;
    private TempBlocks tempBlocks;
    private PowerRegistry registry;
    private PowerManager powers;
    private Telekinesis telekinesis;
    private EventManager events;
    private TrialManager trials;
    private KillerManager killer;
    private PowerMenu menu;

    public static OmnipotencePlugin get() {
        return instance;
    }

    @Override
    public void onEnable() {
        instance = this;
        saveDefaultConfig();

        keys = new Keys(this);
        tempBlocks = new TempBlocks(this);
        registry = new PowerRegistry();
        registry.registerAll();
        powers = new PowerManager(this);
        telekinesis = new Telekinesis(this);
        trials = new TrialManager(this);
        killer = new KillerManager(this);
        events = new EventManager(this);
        menu = new PowerMenu(this);

        killer.registerRecipes();
        events.load();

        getServer().getPluginManager().registerEvents(new GameListener(this), this);
        getServer().getPluginManager().registerEvents(menu, this);
        getServer().getPluginManager().registerEvents(trials, this);
        getServer().getPluginManager().registerEvents(killer, this);

        OmniCommand cmd = new OmniCommand(this);
        PluginCommand pc = getCommand("omnipotence");
        if (pc != null) {
            pc.setExecutor(cmd);
            pc.setTabCompleter(cmd);
        }

        powers.start();
        telekinesis.start();
        events.start();
        trials.start();
        killer.start();

        getLogger().info("Omnipotence enabled with " + registry.all().size() + " powers.");
    }

    @Override
    public void onDisable() {
        if (telekinesis != null) telekinesis.dropAll();
        if (powers != null) powers.shutdown();
        if (events != null) events.save();
        if (tempBlocks != null) tempBlocks.restoreAll();
        if (killer != null) killer.unregisterRecipes();
    }

    public Keys keys() { return keys; }
    public TempBlocks tempBlocks() { return tempBlocks; }
    public PowerRegistry registry() { return registry; }
    public PowerManager powers() { return powers; }
    public Telekinesis telekinesis() { return telekinesis; }
    public EventManager events() { return events; }
    public TrialManager trials() { return trials; }
    public KillerManager killer() { return killer; }
    public PowerMenu menu() { return menu; }
}

package be.betterplugins.bettersleeping.model.world;

import be.betterplugins.bettersleeping.model.ConfigContainer;
import be.betterplugins.core.messaging.logging.BPLogger;
import com.google.inject.Inject;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;

public class WorldStateHandler
{

    private static final String DAYLIGHT_CYCLE = "doDaylightCycle";
    private static final String SLEEPING_PERCENTAGE = "playersSleepingPercentage";

    private final Map<World, WorldState> worldWorldStateMap;
    /**
     * Worlds that are disabled in the config, these are only restored if our temporary changes were left behind
     */
    private final Map<World, WorldState> disabledWorldStateMap;
    private final BPLogger logger;

    /**
     * Contains the original state of each world while our temporary changes are active.
     * This allows us to restore them when the server did not shut down properly.
     */
    private final File file;

    @Inject
    public WorldStateHandler(List<World> worlds, JavaPlugin plugin, ConfigContainer config, BPLogger logger)
    {
        this.logger = logger;
        this.file = new File( plugin.getDataFolder(), "world-states.yml" );
        this.worldWorldStateMap = new HashMap<>();
        this.disabledWorldStateMap = new HashMap<>();
        for (World world : worlds)
        {
            Map<World, WorldState> states = ConfigContainer.isEnabledInConfig( config, world ) ? this.worldWorldStateMap : this.disabledWorldStateMap;
            states.put(world, new WorldState( world, logger ));
        }
    }

    /**
     * Make temporary world state changes to all worlds that are not disabled in the config
     */
    public void setWorldStates(WorldState state)
    {
        YamlConfiguration saved = YamlConfiguration.loadConfiguration( file );
        for (Map.Entry<World, WorldState> entry : worldWorldStateMap.entrySet())
        {
            String key = entry.getKey().getUID().toString();
            ConfigurationSection section = saved.getConfigurationSection( key );
            if (section != null)
            {
                logger.log(Level.CONFIG, "World '" + entry.getKey().getName() + "' was not restored during the last shutdown, using its saved state");
                WorldState original = new WorldState( section.getBoolean(DAYLIGHT_CYCLE, true), section.getInt(SLEEPING_PERCENTAGE, 100) );
                entry.setValue( entry.getValue().recover( state, original ) );
            }

            saved.set( key + "." + DAYLIGHT_CYCLE, entry.getValue().isDoDayLightCycle() );
            saved.set( key + "." + SLEEPING_PERCENTAGE, entry.getValue().getPercentageSetting() );
        }

        // Save before changing anything, so that the original values cannot get lost
        this.save( saved );

        for (World world : worldWorldStateMap.keySet())
        {
            state.applyState( world );
        }

        // A world may have been disabled after a crash. Its saved state is kept until a clean shutdown
        for (Map.Entry<World, WorldState> entry : disabledWorldStateMap.entrySet())
        {
            ConfigurationSection section = saved.getConfigurationSection( entry.getKey().getUID().toString() );
            if (section != null)
            {
                logger.log(Level.CONFIG, "World '" + entry.getKey().getName() + "' was not restored during the last shutdown, using its saved state");
                WorldState original = new WorldState( section.getBoolean(DAYLIGHT_CYCLE, true), section.getInt(SLEEPING_PERCENTAGE, 100) );
                entry.getValue().recover( state, original ).applyState( entry.getKey() );
            }
        }
    }

    /**
     * Revert all temporary changes to their original value
     */
    public void revertWorldStates()
    {
        YamlConfiguration saved = YamlConfiguration.loadConfiguration( file );
        for (Map.Entry<World, WorldState> entry : worldWorldStateMap.entrySet())
        {
            entry.getValue().applyState( entry.getKey() );
            saved.set( entry.getKey().getUID().toString(), null );
        }
        for (World world : disabledWorldStateMap.keySet())
        {
            saved.set( world.getUID().toString(), null );
        }

        // Worlds that are not loaded right now may still have to be restored later
        this.save( saved );
    }

    /**
     * Save the original world states, or delete the file when there is nothing left to restore
     */
    private void save(YamlConfiguration states)
    {
        try
        {
            if (states.getKeys(false).isEmpty())
                Files.deleteIfExists( file.toPath() );
            else
                states.save( file );
        }
        catch (IOException e)
        {
            logger.log(Level.WARNING, "Could not update " + file.getName() + ", game rules may not be restored correctly after a crash: " + e.getMessage());
        }
    }

}

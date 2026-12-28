package model.world;

import be.betterplugins.bettersleeping.model.ConfigContainer;
import be.betterplugins.bettersleeping.model.world.WorldState;
import be.betterplugins.bettersleeping.model.world.WorldStateHandler;
import be.betterplugins.core.messaging.logging.BPLogger;
import org.bukkit.GameRule;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.mockito.MockedStatic;

import java.io.File;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

public class WorldStateHandlerTest
{

    @Rule
    public final TemporaryFolder folder = new TemporaryFolder();

    private JavaPlugin plugin;
    private File file;
    private ConfigContainer config;
    private YamlConfiguration sleepingSettings;

    @Before
    public void setUp()
    {
        plugin = mock(JavaPlugin.class);
        when(plugin.getDataFolder()).thenReturn(folder.getRoot());
        file = new File(folder.getRoot(), "world-states.yml");

        sleepingSettings = new YamlConfiguration();
        config = mock(ConfigContainer.class);
        when(config.getSleeping_settings()).thenReturn(sleepingSettings);
    }

    /**
     * Create a world that remembers its game rules
     */
    private World createWorld(boolean cycle, int percentage)
    {
        Map<GameRule<?>, Object> rules = new HashMap<>();
        rules.put(GameRule.DO_DAYLIGHT_CYCLE, cycle);
        rules.put(GameRule.PLAYERS_SLEEPING_PERCENTAGE, percentage);

        World world = mock(World.class);
        when(world.getUID()).thenReturn(UUID.randomUUID());
        when(world.getGameRuleValue(any(GameRule.class))).thenAnswer(call -> rules.get(call.<GameRule<?>>getArgument(0)));
        when(world.setGameRule(any(), any())).thenAnswer(call -> {
            rules.put(call.getArgument(0), call.getArgument(1));
            return true;
        });
        return world;
    }

    /**
     * Start the plugin. Not calling revertWorldStates afterwards simulates a crash
     */
    private WorldStateHandler start(World... worlds)
    {
        WorldStateHandler handler = new WorldStateHandler(Arrays.asList(worlds), plugin, config, mock(BPLogger.class));
        handler.setWorldStates(new WorldState(false, 200));
        return handler;
    }

    private void assertRules(World world, boolean cycle, int percentage)
    {
        assertEquals(cycle, world.getGameRuleValue(GameRule.DO_DAYLIGHT_CYCLE));
        assertEquals((Integer) percentage, world.getGameRuleValue(GameRule.PLAYERS_SLEEPING_PERCENTAGE));
    }

    private World createNamedWorld(String name, boolean cycle, int percentage)
    {
        World world = createWorld(cycle, percentage);
        when(world.getName()).thenReturn(name);
        return world;
    }

    @Test
    public void testDisabledWorldIsLeftAlone()
    {
        World enabled = createNamedWorld("world", true, 50);
        World disabled = createNamedWorld("creative", true, 50);
        sleepingSettings.set("world_settings.creative.enabled", false);

        WorldStateHandler handler = start(enabled, disabled);
        assertRules(enabled, false, 200);
        assertRules(disabled, true, 50);

        // Changes made while the plugin is running are not reverted
        disabled.setGameRule(GameRule.PLAYERS_SLEEPING_PERCENTAGE, 30);
        handler.revertWorldStates();
        assertRules(enabled, true, 50);
        assertRules(disabled, true, 30);
        verify(disabled, times(1)).setGameRule(any(), any());
        assertFalse(file.exists());
    }

    @Test
    public void testWorldDisabledAfterCrashIsRestored()
    {
        World world = createNamedWorld("creative", true, 50);
        start(world);

        sleepingSettings.set("world_settings.creative.enabled", false);
        start(world);
        assertRules(world, true, 50);
        assertTrue(file.exists());

        // Crash again, before the restored game rules were saved by the server
        world.setGameRule(GameRule.DO_DAYLIGHT_CYCLE, false);
        world.setGameRule(GameRule.PLAYERS_SLEEPING_PERCENTAGE, 200);
        start(world).revertWorldStates();
        assertRules(world, true, 50);
        assertFalse(file.exists());
    }

    @Test
    public void testNormalShutdown()
    {
        World world = createWorld(true, 50);
        WorldStateHandler handler = start(world);
        assertRules(world, false, 200);
        assertTrue(file.exists());

        handler.revertWorldStates();
        assertRules(world, true, 50);
        assertFalse(file.exists());
    }

    @Test
    public void testOriginalsAreRestoredAfterCrashes()
    {
        World normal = createWorld(true, 50);
        World frozen = createWorld(false, 100);
        World sameAsTemporary = createWorld(false, 200);

        start(normal, frozen, sameAsTemporary);
        start(normal, frozen, sameAsTemporary);
        start(normal, frozen, sameAsTemporary).revertWorldStates();

        assertRules(normal, true, 50);
        assertRules(frozen, false, 100);
        assertRules(sameAsTemporary, false, 200);
        assertFalse(file.exists());
    }

    @Test
    public void testChangesAfterCrashAreKept()
    {
        World world = createWorld(true, 50);
        start(world);
        world.setGameRule(GameRule.PLAYERS_SLEEPING_PERCENTAGE, 30);

        start(world).revertWorldStates();
        assertRules(world, true, 30);
    }

    @Test
    public void testUnloadedWorldIsRestoredLater()
    {
        World loaded = createWorld(true, 100);
        World unloaded = createWorld(true, 50);
        start(loaded, unloaded);

        start(loaded).revertWorldStates();
        assertTrue(file.exists());

        start(loaded, unloaded).revertWorldStates();
        assertRules(unloaded, true, 50);
        assertFalse(file.exists());
    }

    @Test
    public void testCrashWithoutSleepingPercentage()
    {
        GameRule<?>[] oldRules = { GameRule.DO_DAYLIGHT_CYCLE };
        World world = createWorld(true, 100);
        try (MockedStatic<GameRule> gameRule = mockStatic(GameRule.class))
        {
            gameRule.when(GameRule::values).thenReturn(oldRules);
            start(world);
            start(world).revertWorldStates();
        }
        assertRules(world, true, 100);
        verify(world, never()).setGameRule(eq(GameRule.PLAYERS_SLEEPING_PERCENTAGE), any());
    }

    @Test
    public void testRenamedSleepingPercentage()
    {
        for (String name : new String[] { "players_sleeping_percentage", "minecraft:players_sleeping_percentage" })
        {
            GameRule<?> renamed = mock(GameRule.class);
            when(renamed.getName()).thenReturn(name);
            GameRule<?>[] newRules = { renamed };
            World world = createWorld(true, 50);
            try (MockedStatic<GameRule> gameRule = mockStatic(GameRule.class))
            {
                gameRule.when(GameRule::values).thenReturn(newRules);
                WorldStateHandler handler = start(world);
                assertRules(world, false, 200);
                handler.revertWorldStates();
            }
            assertRules(world, true, 50);
        }
    }

    @Test
    public void testOriginalsAreSavedBeforeChangingWorlds()
    {
        World world = createWorld(true, 50);
        doThrow(new IllegalStateException("crash")).when(world).setGameRule(any(), any());
        assertThrows(IllegalStateException.class, () -> start(world));
        assertTrue(file.exists());
    }

    @Test
    public void testCrashBeforeWorldsAreChanged()
    {
        World world = createWorld(false, 50);
        start(world);

        // The originals are saved, but the temporary game rules never reached the world
        world.setGameRule(GameRule.DO_DAYLIGHT_CYCLE, false);
        world.setGameRule(GameRule.PLAYERS_SLEEPING_PERCENTAGE, 50);

        start(world).revertWorldStates();
        assertRules(world, false, 50);
        assertFalse(file.exists());
    }

    @Test
    public void testUnreadableFileDoesNotPreventStartup() throws Exception
    {
        // A directory can neither be read nor overwritten as a file
        Files.createDirectory(file.toPath());
        Files.createFile(new File(file, "content").toPath());

        World world = createWorld(true, 50);
        try (MockedStatic<org.bukkit.Bukkit> bukkit = mockStatic(org.bukkit.Bukkit.class))
        {
            bukkit.when(org.bukkit.Bukkit::getLogger).thenReturn(java.util.logging.Logger.getAnonymousLogger());
            start(world).revertWorldStates();
        }
        assertRules(world, true, 50);
    }
}

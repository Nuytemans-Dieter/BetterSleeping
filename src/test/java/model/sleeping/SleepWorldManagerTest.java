package model.sleeping;

import be.betterplugins.bettersleeping.listeners.AnimationHandler;
import be.betterplugins.bettersleeping.model.ConfigContainer;
import be.betterplugins.bettersleeping.model.permissions.BypassChecker;
import be.betterplugins.bettersleeping.model.sleeping.SleepWorldManager;
import be.betterplugins.core.messaging.logging.BPLogger;
import be.betterplugins.core.messaging.messenger.Messenger;
import org.bukkit.Bukkit;
import org.bukkit.GameRule;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitScheduler;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.MockedStatic;

import java.util.Collections;
import java.util.UUID;

import static org.junit.Assert.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

public class SleepWorldManagerTest
{

    private MockedStatic<Bukkit> bukkit;

    @Before
    public void before()
    {
        // The runnables are scheduled, but should not actually run during these tests
        bukkit = mockStatic(Bukkit.class);
        bukkit.when(Bukkit::getScheduler).thenReturn(mock(BukkitScheduler.class));
    }

    @After
    public void tearDown()
    {
        bukkit.close();
    }

    @Test
    public void testRemoveSleeper()
    {
        World world = mock(World.class);
        when(world.getName()).thenReturn("world");
        when(world.getEnvironment()).thenReturn(World.Environment.NORMAL);
        when(world.getGameRuleValue(GameRule.DO_DAYLIGHT_CYCLE)).thenReturn(false);

        Player player = mock(Player.class);
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        when(player.getName()).thenReturn("player");
        when(player.getWorld()).thenReturn(world);
        when(world.getPlayers()).thenReturn(Collections.singletonList(player));

        ConfigContainer config = mock(ConfigContainer.class);
        when(config.getSleeping_settings()).thenReturn(new YamlConfiguration());

        SleepWorldManager manager = new SleepWorldManager(
                Collections.singletonList(world), config, mock(BypassChecker.class), mock(Messenger.class),
                mock(AnimationHandler.class), mock(JavaPlugin.class), mock(BPLogger.class));

        manager.addSleeper(player);
        assertEquals(1, manager.getSleepStatus(world).getNumSleepers());

        manager.removeSleeper(player);
        assertEquals(0, manager.getSleepStatus(world).getNumSleepers());
    }
}

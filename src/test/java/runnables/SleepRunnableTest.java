package runnables;

import be.betterplugins.bettersleeping.api.BecomeDayEvent;
import be.betterplugins.bettersleeping.model.ConfigContainer;
import be.betterplugins.bettersleeping.model.permissions.BypassChecker;
import be.betterplugins.bettersleeping.model.sleeping.SleepWorld;
import be.betterplugins.bettersleeping.runnables.SleepRunnable;
import be.betterplugins.core.messaging.logging.BPLogger;
import be.betterplugins.core.messaging.messenger.Messenger;
import org.bukkit.Bukkit;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.PluginManager;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;

import java.util.Collections;
import java.util.UUID;

import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

public class SleepRunnableTest
{

    private long time;
    private Player player;
    private PluginManager pluginManager;
    private MockedStatic<Bukkit> bukkit;
    private SleepRunnable runnable;

    @Before
    public void before()
    {
        World world = mock(World.class);
        when(world.getName()).thenReturn("world");
        when(world.getEnvironment()).thenReturn(World.Environment.NORMAL);
        when(world.getTime()).thenAnswer(invocation -> time);
        doAnswer(invocation -> time = invocation.getArgument(0)).when(world).setTime(anyLong());

        player = mock(Player.class);
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        when(player.getWorld()).thenReturn(world);
        when(player.isOnline()).thenReturn(true);
        when(world.getPlayers()).thenReturn(Collections.singletonList(player));

        YamlConfiguration settings = new YamlConfiguration();
        settings.set("day_length", 700);
        settings.set("night_length", 500);
        settings.set("night_skip_length", 10);
        ConfigContainer config = mock(ConfigContainer.class);
        when(config.getSleeping_settings()).thenReturn(settings);

        pluginManager = mock(PluginManager.class);
        Server server = mock(Server.class);
        when(server.getPluginManager()).thenReturn(pluginManager);
        bukkit = mockStatic(Bukkit.class);
        bukkit.when(Bukkit::getServer).thenReturn(server);
        bukkit.when(() -> Bukkit.getPlayer(any(UUID.class))).thenReturn(player);

        time = 6000;
        SleepWorld sleepWorld = new SleepWorld(world, config, mock(BypassChecker.class), mock(BPLogger.class));
        runnable = new SleepRunnable(config, sleepWorld, mock(Messenger.class), mock(BPLogger.class));
    }

    @After
    public void tearDown()
    {
        bukkit.close();
    }

    private void runUntilNextDay()
    {
        long previousTime;
        do
        {
            previousTime = time;
            runnable.run();
        }
        while (time >= previousTime);
    }

    private BecomeDayEvent.Cause getCause()
    {
        ArgumentCaptor<BecomeDayEvent> captor = ArgumentCaptor.forClass(BecomeDayEvent.class);
        verify(pluginManager).callEvent(captor.capture());
        return captor.getValue().getCause();
    }

    @Test
    public void testSkippingStormDoesNotSkipNextNight()
    {
        // Sleep during a daytime thunderstorm
        runnable.addSleeper(player);
        runnable.run();
        runnable.run();

        runUntilNextDay();
        assertEquals(BecomeDayEvent.Cause.NATURAL, getCause());
    }

    @Test
    public void testSleepingSkipsNight()
    {
        time = 13000;
        // Let the runnable pick up the new time
        runnable.run();
        runnable.addSleeper(player);
        runUntilNextDay();
        assertEquals(BecomeDayEvent.Cause.SLEEPING, getCause());
    }

    @Test
    public void testSleepingJustBeforeNightSkipsNight()
    {
        // Beds can be used from this time on during rain
        time = 12010;
        // Let the runnable pick up the new time
        runnable.run();
        runnable.addSleeper(player);
        runUntilNextDay();
        assertEquals(BecomeDayEvent.Cause.SLEEPING, getCause());
    }
}

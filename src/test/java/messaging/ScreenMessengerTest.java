package messaging;

import be.betterplugins.bettersleeping.messaging.ScreenMessenger;
import be.betterplugins.core.messaging.logging.BPLogger;
import be.seeseemelk.mockbukkit.MockBukkit;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class ScreenMessengerTest
{

    @Before
    public void before()
    {
        MockBukkit.mock();
    }

    @After
    public void tearDown()
    {
        MockBukkit.unmock();
    }

    /**
     * NPCs never trigger a PlayerJoinEvent, and other plugins may prevent us from receiving it for real players
     */
    @Test
    public void testPlayersWithoutJoinEvent()
    {
        Server server = mock(Server.class);
        when(server.getPluginManager()).thenReturn( mock(PluginManager.class) );
        when(server.getOnlinePlayers()).thenReturn( Collections.emptyList() );

        JavaPlugin plugin = mock(JavaPlugin.class);
        when(plugin.getServer()).thenReturn( server );

        ScreenMessenger messenger = new ScreenMessenger(plugin, Collections.singletonMap("key", "Hello"), "", mock(BPLogger.class));

        Player p1 = mock(Player.class);
        when(p1.getName()).thenReturn( "p1" );
        Player p2 = mock(Player.class);
        when(p2.getName()).thenReturn( "p2" );
        messenger.sendMessage(Arrays.asList(p1, p2), "key");

        verify(p1).sendMessage( contains("Hello") );
        verify(p2).sendMessage( contains("Hello") );
    }
}

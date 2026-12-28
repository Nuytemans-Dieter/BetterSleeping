package model;

import be.betterplugins.bettersleeping.api.BecomeDayEvent;
import be.betterplugins.bettersleeping.listeners.BuffsHandler;
import be.betterplugins.bettersleeping.model.ConfigContainer;
import be.betterplugins.bettersleeping.model.permissions.BypassChecker;
import be.betterplugins.core.messaging.logging.BPLogger;
import be.betterplugins.core.messaging.messenger.Messenger;
import be.betterplugins.core.messaging.messenger.MsgEntry;
import org.bukkit.Bukkit;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.junit.Before;
import org.junit.Test;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;

import java.util.Arrays;
import java.util.Collections;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

public class BuffsHandlerTest
{

    private final Server server = mock(Server.class);
    private final ConsoleCommandSender console = mock(ConsoleCommandSender.class);
    private final Messenger messenger = mock(Messenger.class);
    private final BypassChecker bypassChecker = mock(BypassChecker.class);
    private final YamlConfiguration buffs = new YamlConfiguration();

    private final Player sleeper = setupPlayer("sleeper");
    private final Player nonSleeper = setupPlayer("nonsleeper");
    private final Player bypassed = setupPlayer("bypassed");

    private static Player setupPlayer(String name)
    {
        Player player = mock(Player.class);
        when(player.getName()).thenReturn(name);
        when(player.isOnline()).thenReturn(true);
        return player;
    }

    @Before
    public void setup()
    {
        when(bypassChecker.isPlayerBypassed(bypassed)).thenReturn(true);
        buffs.set("sleeper_commands", Collections.singletonList("slept <user>"));
        buffs.set("non_sleeper_commands", Collections.singletonList("awake <user>"));
    }

    private void becomeDay(BecomeDayEvent.Cause cause)
    {
        ConfigContainer config = mock(ConfigContainer.class);
        when(config.getBuffs()).thenReturn(buffs);

        // Potion effects cannot be created without a server
        try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class);
             MockedStatic<PotionEffectType> types = mockStatic(PotionEffectType.class);
             MockedConstruction<PotionEffect> effects = mockConstruction(PotionEffect.class))
        {
            bukkit.when(Bukkit::getServer).thenReturn(server);
            bukkit.when(Bukkit::getConsoleSender).thenReturn(console);
            PotionEffectType type = mock(PotionEffectType.class);
            types.when(() -> PotionEffectType.getByName(anyString())).thenReturn(type);

            new BuffsHandler(mock(BPLogger.class), messenger, bypassChecker, config).onSetToDay(
                new BecomeDayEvent(mock(World.class), cause, Collections.singletonList(sleeper), Arrays.asList(nonSleeper, bypassed))
            );
        }
    }

    private void verifyCommands()
    {
        verify(server).dispatchCommand(console, "slept sleeper");
        verify(server).dispatchCommand(console, "awake nonsleeper");
        // Bypassed players should not get any commands
        verifyNoMoreInteractions(server);
    }

    /**
     * Commands should run without any (de)buffs, but nobody should be told that they received (de)buffs
     */
    @Test
    public void testCommandsWithoutBuffs()
    {
        becomeDay(BecomeDayEvent.Cause.SLEEPING);

        verifyCommands();
        verifyNoInteractions(messenger);
    }

    @Test
    public void testCommandsWithBuffs()
    {
        buffs.set("sleeper_buffs.speed.time", 20);
        buffs.set("sleeper_buffs.speed.level", 1);
        buffs.set("non_sleeper_debuffs.slow.time", 3);
        buffs.set("non_sleeper_debuffs.slow.level", 1);

        becomeDay(BecomeDayEvent.Cause.SLEEPING);

        verifyCommands();
        verify(messenger).sendMessage(eq(Collections.singletonList(sleeper)), eq("buff_received"), any(MsgEntry.class));
        verify(messenger).sendMessage(eq(Collections.singletonList(nonSleeper)), eq("debuff_received"), any(MsgEntry.class));
        verify(sleeper).addPotionEffects(any());
        verify(nonSleeper).addPotionEffects(any());
        verify(bypassed, never()).addPotionEffects(any());
    }

    @Test
    public void testNoCommandsForOtherCause()
    {
        becomeDay(BecomeDayEvent.Cause.OTHER);

        verifyNoInteractions(server, messenger);
    }

}

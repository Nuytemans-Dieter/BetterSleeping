package api;

import be.betterplugins.bettersleeping.api.BetterSleepingAPI;
import be.betterplugins.bettersleeping.model.sleeping.SleepWorldManager;
import org.bukkit.entity.Player;
import org.junit.Test;

import static org.mockito.Mockito.*;

public class BetterSleepingAPITest
{

    @Test
    public void testPlayerLeaveBedRemovesSleeper()
    {
        SleepWorldManager manager = mock(SleepWorldManager.class);
        Player player = mock(Player.class);

        new BetterSleepingAPI(manager).playerLeavebed(player);

        verify(manager).removeSleeper(player);
        verify(manager, never()).addSleeper(player);
    }
}

package be.betterplugins.bettersleeping.hooks;

import be.betterplugins.bettersleeping.model.sleeping.SleepWorldManager;
import dev.geco.gsit.api.event.PlayerGetUpPoseEvent;
import dev.geco.gsit.api.event.PlayerPoseEvent;
import dev.geco.gsit.objects.IGPoseSeat;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.entity.Pose;
import org.bukkit.event.EventPriority;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.EventExecutor;
import org.bukkit.plugin.PluginManager;
import org.junit.Test;
import org.mockito.ArgumentCaptor;

import java.lang.reflect.Method;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

public class GSitListenerTest
{

    // The shape of the events in current GSit versions
    public interface NewPoseType { Pose getPlayerPose(); }
    public interface NewPose { NewPoseType getPoseType(); }
    public interface NewPoseEvent { NewPose getPose(); }

    @Test
    public void testEventsOfBundledVersion() throws Exception
    {
        World world = mock(World.class);
        when(world.getEnvironment()).thenReturn(World.Environment.NORMAL);
        when(world.getTime()).thenReturn(15000L);
        Player player = mock(Player.class);
        when(player.getWorld()).thenReturn(world);
        SleepWorldManager manager = mock(SleepWorldManager.class);
        when(manager.isWorldEnabled(world)).thenReturn(true);

        GSitListener listener = new GSitListener(manager);
        PluginManager pluginManager = mock(PluginManager.class);
        Plugin plugin = mock(Plugin.class);
        listener.register(pluginManager, plugin);

        ArgumentCaptor<EventExecutor> lay = ArgumentCaptor.forClass(EventExecutor.class);
        ArgumentCaptor<EventExecutor> getUp = ArgumentCaptor.forClass(EventExecutor.class);
        verify(pluginManager).registerEvent(eq(PlayerPoseEvent.class), eq(listener), eq(EventPriority.HIGHEST), lay.capture(), eq(plugin));
        verify(pluginManager).registerEvent(eq(PlayerGetUpPoseEvent.class), eq(listener), eq(EventPriority.HIGHEST), getUp.capture(), eq(plugin));

        IGPoseSeat seat = mock(IGPoseSeat.class);
        when(seat.getPose()).thenReturn(Pose.SLEEPING);
        PlayerPoseEvent poseEvent = mock(PlayerPoseEvent.class);
        when(poseEvent.getPlayer()).thenReturn(player);
        when(poseEvent.getPoseSeat()).thenReturn(seat);
        lay.getValue().execute(listener, poseEvent);
        verify(manager).addSleeper(player);

        PlayerGetUpPoseEvent getUpEvent = mock(PlayerGetUpPoseEvent.class);
        when(getUpEvent.getPlayer()).thenReturn(player);
        getUp.getValue().execute(listener, getUpEvent);
        verify(manager).removeSleeper(player);
    }

    @Test
    public void testPoseOfNewerVersions() throws Exception
    {
        NewPoseEvent event = mock(NewPoseEvent.class, RETURNS_DEEP_STUBS);
        when(event.getPose().getPoseType().getPlayerPose()).thenReturn(Pose.SLEEPING);

        Method[] getters = GSitListener.findPoseGetters(NewPoseEvent.class);
        assertEquals(Pose.SLEEPING, GSitListener.getPose(event, getters));
    }

    @Test
    public void testUnknownEventIsRejected()
    {
        assertThrows(NoSuchMethodException.class, () -> GSitListener.findPoseGetters(Object.class));
    }
}

package be.betterplugins.bettersleeping.hooks;

import be.betterplugins.bettersleeping.model.sleeping.SleepWorldManager;
import be.betterplugins.bettersleeping.util.TimeUtil;
import com.google.inject.Inject;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.entity.Pose;
import org.bukkit.event.Event;
import org.bukkit.event.EventException;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;

import java.lang.reflect.Method;

public class GSitListener implements Listener {

    private static final String EVENT_PACKAGE = "dev.geco.gsit.api.event.";

    private final SleepWorldManager sleepWorldManager;

    @Inject
    public GSitListener( SleepWorldManager sleepWorldManager )
    {
        this.sleepWorldManager = sleepWorldManager;
    }

    /**
     * Listen to the GSit events. These are looked up by name, because they differ between GSit versions
     *
     * @throws ReflectiveOperationException if this GSit version is not supported
     */
    public void register(PluginManager pluginManager, Plugin plugin) throws ReflectiveOperationException
    {
        Class<? extends Event> poseEvent = getEventClass("PlayerPoseEvent");
        Class<? extends Event> getUpEvent;
        try
        {
            getUpEvent = getEventClass("PlayerGetUpPoseEvent");
        }
        catch (ClassNotFoundException ignored)
        {
            // Newer GSit versions
            getUpEvent = getEventClass("PlayerStopPoseEvent");
        }
        Method[] poseGetters = findPoseGetters(poseEvent);

        pluginManager.registerEvent(poseEvent, this, EventPriority.HIGHEST, (listener, event) ->
        {
            try
            {
                onPlayerLay( ((PlayerEvent) event).getPlayer(), getPose(event, poseGetters) );
            }
            catch (ReflectiveOperationException e)
            {
                throw new EventException(e);
            }
        }, plugin);
        pluginManager.registerEvent(getUpEvent, this, EventPriority.HIGHEST,
                (listener, event) -> onPlayerGetUp( ((PlayerEvent) event).getPlayer() ), plugin);
    }

    private Class<? extends Event> getEventClass(String name) throws ClassNotFoundException
    {
        return Class.forName(EVENT_PACKAGE + name).asSubclass(Event.class);
    }

    /**
     * Find the methods which lead from a pose event to the Bukkit pose
     */
    static Method[] findPoseGetters(Class<?> poseEvent) throws NoSuchMethodException
    {
        try
        {
            Method getPoseSeat = poseEvent.getMethod("getPoseSeat");
            return new Method[] { getPoseSeat, getPoseSeat.getReturnType().getMethod("getPose") };
        }
        catch (NoSuchMethodException ignored)
        {
            // Newer GSit versions
            Method getPose = poseEvent.getMethod("getPose");
            Method getPoseType = getPose.getReturnType().getMethod("getPoseType");
            return new Method[] { getPose, getPoseType, getPoseType.getReturnType().getMethod("getPlayerPose") };
        }
    }

    static Object getPose(Object poseEvent, Method[] poseGetters) throws ReflectiveOperationException
    {
        Object result = poseEvent;
        for (Method getter : poseGetters)
            result = getter.invoke(result);
        return result;
    }

    private void onPlayerLay(Player player, Object pose)
    {
        World world = player.getWorld();

        // If time for sleeping has not come yet, don't count the event
        if (! TimeUtil.isSleepPossible( world ))
        {
            return;
        }

        // Don't handle disabled worlds
        if ( !sleepWorldManager.isWorldEnabled( world ) )
        {
            return;
        }

        if (pose == Pose.SLEEPING)
        {
            sleepWorldManager.addSleeper(player);
        }
    }

    private void onPlayerGetUp(Player player)
    {
        // Don't handle disabled worlds
        if ( ! sleepWorldManager.isWorldEnabled( player.getWorld() ))
        {
            return;
        }

        this.sleepWorldManager.removeSleeper( player );
    }
}

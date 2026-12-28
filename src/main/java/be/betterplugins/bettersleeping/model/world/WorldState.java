package be.betterplugins.bettersleeping.model.world;

import be.betterplugins.core.messaging.logging.BPLogger;
import org.bukkit.GameRule;
import org.bukkit.World;

import java.util.logging.Level;

public class WorldState
{

    private final boolean doDayLightCycle;
    private final boolean supportsSleepingPercentage;
    private final int percentageSetting;

    /**
     * Capture the world state of a given world.
     * This state can be copied to any other world, or be used to make temporary state changes to the given world.
     *
     * @param world the world for which we want to capture the state.
     */
    public WorldState(final World world, BPLogger logger)
    {
        Boolean doTime = world.getGameRuleValue(GameRule.DO_DAYLIGHT_CYCLE);
        this.doDayLightCycle = doTime == null || doTime;

        this.supportsSleepingPercentage = this.hasSleepingPercentage();
        if (supportsSleepingPercentage)
        {
            Integer percentage = world.getGameRuleValue(GameRule.PLAYERS_SLEEPING_PERCENTAGE);
            this.percentageSetting = percentage == null ? 100 : percentage;
        }
        else
        {
            this.percentageSetting = 100;
        }

        logger.log(Level.FINER, "Worldstate for world '" + world.getName() + "': Cycle time: " + doDayLightCycle + ", 1.17+? " + supportsSleepingPercentage + ", percentage setting? " + percentageSetting);
    }

    private boolean hasSleepingPercentage()
    {
        for (GameRule rule : GameRule.values())
        {
            // Renamed in newer Minecraft versions, where Paper also adds a namespace: "minecraft:players_sleeping_percentage"
            String name = rule.getName();
            if (name.equalsIgnoreCase("playersSleepingPercentage") || name.endsWith("players_sleeping_percentage"))
                return true;
        }
        return false;
    }

    /**
     * Manually create a world state that can be applied to any world.
     *
     * @param doDayLightCycle the value to which DoDayLightCycle should be set in this state.
     */
    public WorldState(final boolean doDayLightCycle, final int percentageSetting)
    {
        this.doDayLightCycle = doDayLightCycle;
        this.supportsSleepingPercentage = this.hasSleepingPercentage();
        this.percentageSetting = percentageSetting;
    }

    /**
     * Update the given world to this state.
     *
     * @param world the world whose state is to be modified.
     */
    public void applyState(final World world)
    {
        world.setGameRule( GameRule.DO_DAYLIGHT_CYCLE, this.doDayLightCycle );
        if (this.supportsSleepingPercentage)
        {
            world.setGameRule( GameRule.PLAYERS_SLEEPING_PERCENTAGE, this.percentageSetting );
        }
    }

    /**
     * Replace the values that were left behind by our temporary state, e.g. because the server crashed.
     * A value is only replaced when it still equals the temporary value, any other value was set by someone else.
     *
     * @param temporary the temporary state that is applied while BetterSleeping is active
     * @param original  the original state that was saved before the temporary state was applied
     * @return the state that should be restored
     */
    WorldState recover(WorldState temporary, WorldState original)
    {
        return new WorldState(
                this.doDayLightCycle == temporary.doDayLightCycle ? original.doDayLightCycle : this.doDayLightCycle,
                this.percentageSetting == temporary.percentageSetting ? original.percentageSetting : this.percentageSetting
        );
    }

    boolean isDoDayLightCycle()
    {
        return doDayLightCycle;
    }

    int getPercentageSetting()
    {
        return percentageSetting;
    }
}

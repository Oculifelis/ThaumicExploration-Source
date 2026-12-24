package com.thaumaturgicexploration.seal;

import com.leclowndu93150.thaumaturge.api.aspect.AspectList;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aspect.IAspectSource;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;

/**
 * A bound jar as Thaumaturge's infusion matrix, goggles and other jar users see it. The original's was a warded jar
 * underneath, so it fed infusions like one.
 */
public record BoundJarSource(BoundJarBlockEntity jar) implements IAspectSource {
    @Override
    public boolean isBlocked() {
        return false;
    }

    @Override
    public boolean accepts(Holder<IAspect> aspect) {
        return jar.spaceFor(aspect, Direction.UP) > 0;
    }

    @Override
    public AspectList getAspects() {
        return jar.contents();
    }

    @Override
    public void setAspects(AspectList aspects) {
        jar.contents().entries().forEach(held -> jar.takeEssentia(held.aspect(), held.amount(), Direction.UP));
        aspects.entries().stream().findFirst().ifPresent(first -> jar.addEssentia(first.aspect(), first.amount(), Direction.UP));
    }

    @Override
    public int fill(Holder<IAspect> aspect, int amount) {
        return amount - jar.addEssentia(aspect, amount, Direction.UP);
    }

    /** All or nothing, as the contract asks. */
    @Override
    public boolean drain(Holder<IAspect> aspect, int amount) {
        return amountOf(aspect) >= amount && jar.takeEssentia(aspect, amount, Direction.UP) == amount;
    }
}

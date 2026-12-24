package com.thaumaturgicexploration.util;

import com.leclowndu93150.thaumaturge.api.aspect.AspectList;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aspect.IAspectContainer;
import java.util.function.Supplier;
import net.minecraft.core.Holder;

/** Aspects a block only shows, with their amounts, to goggles: nothing goes in or out this way. */
public record AspectDisplay(Supplier<AspectList> shown) implements IAspectContainer {
    @Override
    public boolean accepts(Holder<IAspect> aspect) {
        return false;
    }

    @Override
    public AspectList getAspects() {
        return shown.get();
    }

    @Override
    public void setAspects(AspectList aspects) {
    }

    @Override
    public int fill(Holder<IAspect> aspect, int amount) {
        return amount;
    }

    @Override
    public boolean drain(Holder<IAspect> aspect, int amount) {
        return false;
    }
}

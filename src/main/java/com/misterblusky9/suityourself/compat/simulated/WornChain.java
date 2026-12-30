package com.misterblusky9.suityourself.compat.simulated;

import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import net.minecraft.world.entity.player.Player;

import java.util.AbstractList;
import java.util.List;

public final class WornChain extends AbstractList<ClientSubLevel> {
    public final Player wearer;
    private final List<ClientSubLevel> parts;

    public WornChain(Player wearer, List<ClientSubLevel> parts) {
        this.wearer = wearer;
        this.parts = parts;
    }

    @Override
    public ClientSubLevel get(int index) {
        return parts.get(index);
    }

    @Override
    public int size() {
        return parts.size();
    }
}

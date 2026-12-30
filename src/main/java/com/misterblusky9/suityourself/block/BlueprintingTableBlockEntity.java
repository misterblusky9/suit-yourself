package com.misterblusky9.suityourself.block;

import com.misterblusky9.suityourself.build.BuildHostBlockEntity;
import com.misterblusky9.suityourself.build.Handle;
import com.misterblusky9.suityourself.build.TriggerFrequency;
import com.misterblusky9.suityourself.build.Triggers;
import com.misterblusky9.suityourself.item.HardPointItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Vector3d;

import java.util.List;

public final class BlueprintingTableBlockEntity extends BuildHostBlockEntity {
    static final double FLOAT_HEIGHT = 1.5;
    private static final double SHEET_HEIGHT = 14.5 / 16.0;
    private static final double GAP = 1.0 / 16.0;
    private static final double[] HARD_POINT_EXTENT = {-0.5, -0.5, -0.5, 0.5, 0.5, 0.75};
    private TableTransform transform = TableTransform.UP;

    public BlueprintingTableBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.BLUEPRINTING_TABLE.get(), pos, state);
    }

    public ItemStack mounted() {
        return stackIn(0);
    }

    public TableTransform transform() {
        return transform.shownFor(mounted());
    }

    public void cycleTransform() {
        transform = transform.next(mounted());
        sync();
    }

    public List<ItemStack> link() {
        return level == null ? TriggerFrequency.NONE : TriggerFrequency.of(mounted(), level.registryAccess());
    }

    public void link(int index, ItemStack frequency) {
        if (level == null || level.isClientSide || !(index < TriggerFrequency.LINK
                ? Triggers.has(mounted()) : Triggers.uses(mounted()))) return;
        TriggerFrequency.set(mounted(), index, frequency, level.registryAccess());
        sync();
    }

    public Quaterniond mountOrientation() {
        return transform().orientation(mounted(), getBlockState().getValue(BlueprintingTableBlock.FACING).toYRot());
    }

    public Vec3 mountCentre() {
        Handle handle = Handle.of(mounted());
        double[] extent = handle == null ? HARD_POINT_EXTENT : handle.extent();
        Quaterniond turn = mountOrientation();
        double lowest = 0.0;
        for (int corner = 0; corner < 8; corner++)
            lowest = Math.min(lowest, turn.transform(new Vector3d(extent[(corner & 1) * 3],
                    extent[(corner >> 1 & 1) * 3 + 1], extent[(corner >> 2 & 1) * 3 + 2])).y);
        return new Vec3(0.5, Math.max(FLOAT_HEIGHT, SHEET_HEIGHT + GAP - lowest * HardPointItem.SCALE), 0.5);
    }

    @Override
    public Vec3 siteCentre(Site site) {
        Handle handle = Handle.of(mounted());
        if (handle == null) return mountCentre();
        Vector3d mount = mountOrientation().transform(handle.mount(site.bone()).mul(HardPointItem.SCALE));
        return mountCentre().add(mount.x, mount.y, mount.z);
    }

    @Override
    public Quaterniond siteOrientation(Site site) {
        return site.bone().spot() ? mountOrientation().mul(site.bone().facing().turn()) : mountOrientation();
    }

    @Override
    public double siteScale(Site site) {
        Handle handle = Handle.of(mounted());
        return handle == null ? HardPointItem.SCALE : HardPointItem.SCALE * handle.size(site.bone());
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putInt("Transform", transform.ordinal());
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        transform = TableTransform.byIndex(tag.getInt("Transform"));
    }
}

package com.misterblusky9.suityourself.compat.simulated;

import com.misterblusky9.suityourself.SuitYourself;
import com.misterblusky9.suityourself.item.ModCreativeTabs;
import com.misterblusky9.suityourself.network.ModNetwork;
import dev.ryanhcode.sable.companion.math.BoundingBox3d;
import dev.simulated_team.simulated.content.entities.diagram.DiagramConfig;
import dev.simulated_team.simulated.content.entities.diagram.DiagramEntity;
import dev.simulated_team.simulated.index.SimEntityTypes;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public final class HandheldDiagrams {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(SuitYourself.MOD_ID);
    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, SuitYourself.MOD_ID);

    public static final DeferredItem<HandheldDiagramItem> ITEM = ITEMS.register("handheld_diagram",
            () -> new HandheldDiagramItem(new Item.Properties()));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CompoundTag>> SETTINGS =
            COMPONENTS.registerComponentType("handheld_diagram_settings", builder -> builder
                    .persistent(CompoundTag.CODEC)
                    .networkSynchronized(ByteBufCodecs.COMPOUND_TAG));

    private static final double FACE_YAW = 180.0D;

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        COMPONENTS.register(modBus);
        modBus.addListener(HandheldDiagrams::addToTab);
        ModNetwork.extra(registrar -> registrar.playToServer(HandheldDiagramPayload.TYPE,
                HandheldDiagramPayload.STREAM_CODEC, (payload, context) -> context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer player) payload.handle(player);
                })));
    }

    private static void addToTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == ModCreativeTabs.MAIN.getKey()) event.accept(ITEM.get());
    }

    public static DiagramConfig read(@Nullable CompoundTag saved, Level level) {
        DiagramConfig config = DiagramConfig.makeDefault(DiagramEntity.create(SimEntityTypes.CONTRAPTION_DIAGRAM.get(), level));
        config.setYaw(FACE_YAW);
        config.getNoteConfigs().setNoteYaw(FACE_YAW);
        if (saved == null || !saved.contains("groups", Tag.TAG_LIST)) return config;
        List<ResourceLocation> groups = new ObjectArrayList<>();
        for (Tag group : saved.getList("groups", Tag.TAG_STRING)) {
            ResourceLocation id = ResourceLocation.tryParse(group.getAsString());
            if (id != null) groups.add(id);
        }
        DiagramConfig.NoteConfigs note = config.getNoteConfigs();
        if (saved.contains("note", Tag.TAG_COMPOUND)) {
            CompoundTag saveNote = saved.getCompound("note");
            double[] box = new double[6];
            ListTag scope = saveNote.getList("scope", Tag.TAG_DOUBLE);
            for (int i = 0; i < 6 && i < scope.size(); i++) box[i] = scope.getDouble(i);
            note = new DiagramConfig.NoteConfigs(new BoundingBox3d(box[0], box[1], box[2], box[3], box[4], box[5]),
                    saveNote.getDouble("yaw"), saveNote.getDouble("pitch"), saveNote.getBoolean("active"));
        }
        return new DiagramConfig(groups, saved.getBoolean("centre"), saved.getBoolean("merge"),
                saved.getDouble("yaw"), saved.getDouble("pitch"), note);
    }

    public static CompoundTag write(DiagramConfig config) {
        CompoundTag tag = new CompoundTag();
        ListTag groups = new ListTag();
        for (ResourceLocation id : config.enabledForceGroups()) groups.add(StringTag.valueOf(id.toString()));
        tag.put("groups", groups);
        tag.putBoolean("centre", config.displayCenterOfMass());
        tag.putBoolean("merge", config.mergeForces());
        tag.putDouble("yaw", config.yaw());
        tag.putDouble("pitch", config.pitch());
        DiagramConfig.NoteConfigs note = config.getNoteConfigs();
        CompoundTag saveNote = new CompoundTag();
        BoundingBox3d box = note.getNoteScope();
        ListTag scope = new ListTag();
        for (double value : new double[] {box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ()})
            scope.add(DoubleTag.valueOf(Double.isFinite(value) ? value : 0.0D));
        saveNote.put("scope", scope);
        saveNote.putDouble("yaw", note.getNoteYaw());
        saveNote.putDouble("pitch", note.getNotePitch());
        saveNote.putBoolean("active", note.isActive());
        tag.put("note", saveNote);
        return tag;
    }

    private HandheldDiagrams() {}
}

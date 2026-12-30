package com.misterblusky9.suityourself.menu;

import com.misterblusky9.suityourself.block.BlueprintingTableBlockEntity;
import com.misterblusky9.suityourself.block.ModBlocks;
import com.misterblusky9.suityourself.block.TableTransform;
import com.misterblusky9.suityourself.build.TriggerFrequency;
import com.misterblusky9.suityourself.build.Triggers;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

public final class BlueprintingTableMenu extends AbstractContainerMenu {
    public static final int SLOT_X = 26;
    public static final int SLOT_Y = 20;
    public static final int LINK_X = 134;
    public static final int LINK_Y = 140;
    public static final int LINK_ROW = 19;
    public static final int CYCLE = 0;
    private static final int INVENTORY_START = 1;
    private static final int INVENTORY_END = INVENTORY_START + 36;
    private static final int LINK_START = INVENTORY_END;
    private static final int LINK_END = LINK_START + TriggerFrequency.SIZE + TriggerFrequency.LINK;
    private final @Nullable BlueprintingTableBlockEntity table;
    private final Player player;
    private final DataSlot transform;

    public BlueprintingTableMenu(int id, Inventory inventory) {
        this(id, inventory, null);
    }

    public BlueprintingTableMenu(int id, Inventory inventory, @Nullable BlueprintingTableBlockEntity table) {
        super(ModMenus.BLUEPRINTING_TABLE.get(), id);
        this.table = table;
        this.player = inventory.player;
        addSlot(table == null ? new MountSlot(new SimpleContainer(1)) : new TableSlot(table));
        for (int row = 0; row < 3; row++)
            for (int column = 0; column < 9; column++)
                addSlot(new Slot(inventory, 9 + row * 9 + column, 8 + column * 18, 51 + row * 18));
        for (int column = 0; column < 9; column++) addSlot(new Slot(inventory, column, 8 + column * 18, 109));
        SimpleContainer shown = new SimpleContainer(LINK_END - LINK_START);
        for (int index = 0; index < LINK_END - LINK_START; index++) addSlot(new LinkSlot(shown, index));
        transform = addDataSlot(table == null ? DataSlot.standalone() : new DataSlot() {
            @Override
            public int get() {
                return table.transform().ordinal();
            }

            @Override
            public void set(int value) {}
        });
    }

    public boolean hasTrigger() {
        return Triggers.has(slots.getFirst().getItem());
    }

    public boolean hasUse() {
        return Triggers.uses(slots.getFirst().getItem());
    }

    public int linkRows() {
        return (hasTrigger() ? 1 : 0) + (hasUse() ? 1 : 0);
    }

    public static boolean isUseLink(@Nullable Slot slot) {
        return slot instanceof LinkSlot link && link.frequency >= TriggerFrequency.LINK;
    }

    public static boolean isLink(@Nullable Slot slot) {
        return slot instanceof LinkSlot;
    }

    @Override
    public void clicked(int index, int button, ClickType type, Player user) {
        if (index < LINK_START || index >= LINK_END) {
            super.clicked(index, button, type, user);
            return;
        }
        Slot slot = slots.get(index);
        if (!slot.isActive() || !user.mayBuild()) return;
        if (type == ClickType.PICKUP) slot.set(getCarried().isEmpty() ? ItemStack.EMPTY : getCarried().copyWithCount(1));
        else if (type == ClickType.QUICK_MOVE) slot.set(ItemStack.EMPTY);
        else if (type == ClickType.CLONE && user.hasInfiniteMaterials() && getCarried().isEmpty())
            setCarried(slot.getItem().copyWithCount(slot.getItem().getMaxStackSize()));
    }

    @Override
    public boolean canDragTo(Slot slot) {
        return !isLink(slot) && super.canDragTo(slot);
    }

    @Override
    public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        return !isLink(slot) && super.canTakeItemForPickAll(stack, slot);
    }

    public TableTransform transform() {
        return TableTransform.byIndex(transform.get());
    }

    @Override
    public boolean clickMenuButton(Player user, int button) {
        if (button != CYCLE || !user.mayBuild()) return false;
        if (table != null) table.cycleTransform();
        return true;
    }

    @Override
    public boolean stillValid(Player user) {
        return table == null || Container.stillValidBlockEntity(table, user);
    }

    @Override
    public ItemStack quickMoveStack(Player user, int index) {
        Slot slot = slots.get(index);
        if (isLink(slot) || !slot.hasItem()) return ItemStack.EMPTY;
        if (index == 0) {
            if (!slot.mayPickup(user) || !fits(user.getInventory(), slot.getItem())) return ItemStack.EMPTY;
            ItemStack taken = slot.remove(1);
            slot.onTake(user, taken);
            moveItemStackTo(taken, INVENTORY_START, INVENTORY_END, true);
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        Slot mount = slots.getFirst();
        if (mount.hasItem() || !mount.mayPlace(stack)) return ItemStack.EMPTY;
        mount.setByPlayer(stack.split(1), ItemStack.EMPTY);
        slot.setChanged();
        return ItemStack.EMPTY;
    }

    private static boolean fits(Inventory inventory, ItemStack stack) {
        return inventory.getFreeSlot() >= 0 || inventory.getSlotWithRemainingSpace(stack) >= 0;
    }

    private final class LinkSlot extends Slot {
        private final int frequency;
        private final boolean alone;

        LinkSlot(Container container, int index) {
            super(container, index, LINK_X + index % TriggerFrequency.LINK * 18,
                    LINK_Y + (index < TriggerFrequency.SIZE ? index / TriggerFrequency.LINK * LINK_ROW : 0));
            alone = index >= TriggerFrequency.SIZE;
            frequency = alone ? index - TriggerFrequency.LINK : index;
        }

        @Override
        public boolean isActive() {
            return frequency < TriggerFrequency.LINK ? hasTrigger() : hasUse() && alone != hasTrigger();
        }

        @Override
        public ItemStack getItem() {
            return table == null ? super.getItem() : isActive() ? table.link().get(frequency) : ItemStack.EMPTY;
        }

        @Override
        public boolean hasItem() {
            return !getItem().isEmpty();
        }

        @Override
        public void set(ItemStack stack) {
            if (table == null) super.set(stack);
            else table.link(frequency, stack);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }

        @Override
        public boolean mayPickup(Player user) {
            return false;
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }
    }

    private class MountSlot extends Slot {
        MountSlot(Container container) {
            super(container, 0, SLOT_X, SLOT_Y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return player.mayBuild() && ModBlocks.BLUEPRINTING_TABLE.get().activatedBy(stack);
        }

        @Override
        public boolean mayPickup(Player user) {
            return user.mayBuild();
        }

        @Override
        public int getMaxStackSize() {
            return 1;
        }
    }

    private final class TableSlot extends MountSlot {
        private final BlueprintingTableBlockEntity host;

        TableSlot(BlueprintingTableBlockEntity host) {
            super(new SimpleContainer(1));
            this.host = host;
        }

        @Override
        public ItemStack getItem() {
            return host.mounted();
        }

        @Override
        public boolean hasItem() {
            return !host.mounted().isEmpty();
        }

        @Override
        public void set(ItemStack stack) {
            host.place(player, 0, stack);
        }

        @Override
        public void setByPlayer(ItemStack stack, ItemStack previous) {
            host.place(player, 0, stack);
            if (!stack.isEmpty() && !previous.isEmpty()) host.collected(player, previous);
        }

        @Override
        public ItemStack remove(int count) {
            host.labelSlot(0);
            return host.items().extractItem(0, count, false);
        }

        @Override
        public void onTake(Player user, ItemStack stack) {
            host.collected(user, stack);
        }

        @Override
        public void setChanged() {}
    }
}

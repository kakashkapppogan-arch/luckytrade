package com.luckytrade.screen;

import com.luckytrade.block.ModBlocks;
import com.luckytrade.logic.ItemValues;
import com.luckytrade.logic.Odds;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.*;
import net.minecraft.screen.slot.Slot;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;

public class CasinoScreenHandler extends ScreenHandler {
    public static final int SPIN = 0, MINUS = 1, PLUS = 2, MAX = 3, SELECT = 100;
    public static final int SPIN_TICKS = 60;
    /** 0 приз, 1 кол-во, 2 тики вращения, 3 результат, 4 шанс*10000, 5 позиция стрелки*10000 */
    private final PropertyDelegate props = new ArrayPropertyDelegate(6);
    private final Inventory stake = new SimpleInventory(9);
    private final ScreenHandlerContext context;
    private ItemStack pending = ItemStack.EMPTY;

    public CasinoScreenHandler(int syncId, PlayerInventory inv) {
        this(syncId, inv, ScreenHandlerContext.EMPTY);
    }

    public CasinoScreenHandler(int syncId, PlayerInventory inv, ScreenHandlerContext context) {
        super(ModScreenHandlers.CASINO, syncId);
        this.context = context;
        props.set(0, -1);
        props.set(1, 1);
        for (int i = 0; i < 9; i++) {
            addSlot(new Slot(stake, i, 13 + i % 3 * 18, 35 + i / 3 * 18) {
                @Override
                public boolean canInsert(ItemStack s) {
                    return ItemValues.isStakeable(s);
                }
            });
        }
        for (int row = 0; row < 3; row++)
            for (int col = 0; col < 9; col++) addSlot(new Slot(inv, col + row * 9 + 9, 48 + col * 18, 150 + row * 18));
        for (int col = 0; col < 9; col++) addSlot(new Slot(inv, col, 48 + col * 18, 208));
        addProperties(props);
    }

    public Item target() {
        int i = props.get(0);
        var list = ItemValues.targets();
        return i >= 0 && i < list.size() ? list.get(i) : null;
    }

    public int count() { return props.get(1); }
    public int spinTicks() { return props.get(2); }
    public int result() { return props.get(3); }
    public double spinChance() { return props.get(4) / 10000.0; }
    public double pointer() { return props.get(5) / 10000.0; }

    public double stakeValue() {
        double sum = 0;
        for (int i = 0; i < stake.size(); i++) sum += ItemValues.stackValue(stake.getStack(i));
        return sum;
    }

    public double prizeValue() {
        Item t = target();
        return t == null ? 0 : ItemValues.unitValue(t) * count();
    }

    public double chance() {
        return Odds.chance(stakeValue(), prizeValue());
    }

    @Override
    public boolean onButtonClick(PlayerEntity player, int id) {
        if (spinTicks() > 0) return false;
        Item t = target();
        if (id == SPIN) return spin(player);
        if (id >= SELECT && id - SELECT < ItemValues.targets().size()) {
            props.set(0, id - SELECT);
            props.set(1, 1);
        } else if (t != null && (id == MINUS || id == PLUS || id == MAX)) {
            int next = id == MINUS ? count() - 1 : id == PLUS ? count() + 1 : t.getMaxCount();
            props.set(1, Math.max(1, Math.min(t.getMaxCount(), next)));
        } else {
            return false;
        }
        props.set(3, 0);
        sendContentUpdates();
        return true;
    }

    private boolean spin(PlayerEntity player) {
        double chance = chance();
        Item t = target();
        if (t == null || chance <= 0) return false;
        if (player.getWorld().isClient) return true;

        double roll = player.getRandom().nextDouble();
        int result = 1;
        if (roll < chance) {
            int n = count();
            result = 2;
            if (n * 2 <= t.getMaxCount() && player.getRandom().nextDouble() < Odds.JACKPOT_CHANCE) {
                n *= 2;
                result = 3;
            }
            pending = new ItemStack(t, n);
        }
        for (int i = 0; i < stake.size(); i++) stake.setStack(i, ItemStack.EMPTY);
        props.set(2, SPIN_TICKS);
        props.set(3, result);
        props.set(4, (int) Math.round(chance * 10000));
        // стрелка всегда встаёт в тот сектор, который соответствует результату
        props.set(5, (int) (roll * 10000));
        sendContentUpdates();
        return true;
    }

    public void tickSpin(ServerPlayerEntity player) {
        if (spinTicks() <= 0) return;
        props.set(2, spinTicks() - 1);
        if (spinTicks() == 0) {
            boolean won = result() >= 2;
            if (won) {
                player.getInventory().offerOrDrop(pending);
                pending = ItemStack.EMPTY;
            }
            SoundEvent s = result() == 3 ? SoundEvents.UI_TOAST_CHALLENGE_COMPLETE
                    : won ? SoundEvents.ENTITY_PLAYER_LEVELUP : SoundEvents.ENTITY_VILLAGER_NO;
            player.getWorld().playSound(null, player.getBlockPos(), s, SoundCategory.PLAYERS, 1f, 1f);
        }
        sendContentUpdates();
    }

    @Override
    public ItemStack quickMove(PlayerEntity player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasStack()) return ItemStack.EMPTY;
        ItemStack stack = slot.getStack();
        ItemStack copy = stack.copy();
        if (index < 9) {
            if (!insertItem(stack, 9, slots.size(), true)) return ItemStack.EMPTY;
        } else if (spinTicks() > 0 || !ItemValues.isStakeable(stack) || !insertItem(stack, 0, 9, false)) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) slot.setStack(ItemStack.EMPTY);
        else slot.markDirty();
        return copy;
    }

    @Override
    public boolean canUse(PlayerEntity player) {
        return canUse(context, player, ModBlocks.CASINO_TABLE);
    }

    @Override
    public void onClosed(PlayerEntity player) {
        super.onClosed(player);
        if (player.getWorld().isClient) return;
        dropInventory(player, stake);
        // закрыли во время вращения: выигрыш не теряется
        if (!pending.isEmpty()) {
            dropInventory(player, new SimpleInventory(pending.copy()));
            pending = ItemStack.EMPTY;
        }
    }
}

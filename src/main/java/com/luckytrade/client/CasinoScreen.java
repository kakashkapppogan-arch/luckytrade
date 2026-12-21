package com.luckytrade.client;

import com.luckytrade.logic.ItemValues;
import com.luckytrade.screen.CasinoScreenHandler;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.Slot;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.Locale;

public class CasinoScreen extends HandledScreen<CasinoScreenHandler> {
    private static final int GOLD = 0xFFFFC83D, WHITE = 0xFFF5F0E1, GRAY = 0xFFB9B0C9,
            GREEN = 0xFF2FBF71, RED = 0xFFB8324B, PANEL = 0xFF241833, DARK = 0xFF140D1F;
    private static final int COLS = 4, ROWS = 4, GX = 174, GY = 36, CX = 120, CY = 60;

    private TextFieldWidget search;
    private List<Item> shown = ItemValues.targets();
    private int scroll;
    private int lastSegment = -1;

    public CasinoScreen(CasinoScreenHandler handler, PlayerInventory inv, Text title) {
        super(handler, inv, title);
        backgroundWidth = 256;
        backgroundHeight = 232;
    }

    @Override
    protected void init() {
        super.init();
        search = new TextFieldWidget(textRenderer, x + GX, y + 21, 72, 12, Text.translatable("gui.luckytrade.search"));
        search.setPlaceholder(Text.translatable("gui.luckytrade.search"));
        search.setChangedListener(q -> {
            String needle = q.toLowerCase(Locale.ROOT);
            shown = ItemValues.targets().stream()
                    .filter(i -> new ItemStack(i).getName().getString().toLowerCase(Locale.ROOT).contains(needle))
                    .toList();
            scroll = 0;
        });
        addDrawableChild(search);
    }

    private void box(DrawContext c, int bx, int by, int w, int h, int border, int fill) {
        c.fill(bx, by, bx + w, by + h, border);
        c.fill(bx + 1, by + 1, bx + w - 1, by + h - 1, fill);
    }

    private void button(DrawContext c, String label, int bx, int by, int w, int h, boolean on, int mx, int my) {
        boolean hover = on && over(mx, my, bx, by, w, h);
        box(c, x + bx, y + by, w, h, on ? GOLD : 0xFF5A5068, hover ? 0xFFD6455F : on ? RED : 0xFF332A40);
        c.drawCenteredTextWithShadow(textRenderer, label, x + bx + w / 2, y + by + (h - 8) / 2, on ? WHITE : GRAY);
    }

    private boolean over(double mx, double my, int bx, int by, int w, int h) {
        return mx >= x + bx && mx < x + bx + w && my >= y + by && my < y + by + h;
    }

    @Override
    protected void drawBackground(DrawContext c, float delta, int mx, int my) {
        box(c, x - 2, y - 2, backgroundWidth + 4, backgroundHeight + 4, GOLD, DARK);
        c.fill(x, y, x + backgroundWidth, y + backgroundHeight, PANEL);
        c.fill(x, y, x + backgroundWidth, y + 17, DARK);
        // бегущие лампочки
        long phase = System.currentTimeMillis() / 250;
        for (int i = 0; i < 32; i++) {
            int lx = x + 3 + i * 8;
            c.fill(lx, y + 15, lx + 2, y + 17, (i + phase) % 3 == 0 ? GOLD : 0xFF6B5320);
        }
        for (Slot s : handler.slots) box(c, x + s.x - 1, y + s.y - 1, 18, 18, s.id < 9 ? GOLD : 0xFF5A5068, DARK);

        boolean spinning = handler.spinTicks() > 0;
        double chance = spinning || handler.result() != 0 ? handler.spinChance() : handler.chance();
        double pos = handler.pointer();
        if (spinning) {
            double p = Math.min(1, (CasinoScreenHandler.SPIN_TICKS - handler.spinTicks() + delta) / CasinoScreenHandler.SPIN_TICKS);
            pos -= Math.pow(1 - p, 3) * 5;
            pos -= Math.floor(pos);
            int segment = (int) (pos * 12);
            if (segment != lastSegment) {
                client.getSoundManager().play(PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.8f));
                lastSegment = segment;
            }
        }
        drawWheel(c, x + CX, y + CY, chance);
        double a = pos * Math.PI * 2;
        int px = x + CX + (int) Math.round(Math.sin(a) * 30), py = y + CY - (int) Math.round(Math.cos(a) * 30);
        box(c, px - 3, py - 3, 7, 7, DARK, WHITE);

        Item target = handler.target();
        if (target != null) c.drawItem(new ItemStack(target), x + CX - 8, y + CY - 8);

        // сетка призов
        for (int i = 0; i < COLS * ROWS; i++) {
            int bx = x + GX + i % COLS * 18, by = y + GY + i / COLS * 18;
            int index = scroll * COLS + i;
            Item item = index < shown.size() ? shown.get(index) : null;
            box(c, bx, by, 18, 18, item != null && item == target ? GREEN : 0xFF5A5068, DARK);
            if (item != null) c.drawItem(new ItemStack(item), bx + 1, by + 1);
        }

        button(c, "-", GX, 112, 14, 14, target != null && !spinning, mx, my);
        button(c, "+", GX + 40, 112, 14, 14, target != null && !spinning, mx, my);
        button(c, "max", GX + 55, 112, 18, 14, target != null && !spinning, mx, my);
        c.drawCenteredTextWithShadow(textRenderer, "x" + handler.count(), x + GX + 27, y + 115, WHITE);
        button(c, Text.translatable("gui.luckytrade.spin").getString(), 80, 119, 80, 18,
                !spinning && handler.chance() > 0, mx, my);
    }

    private void drawWheel(DrawContext c, int cx, int cy, double chance) {
        int r = 36, inner = 23;
        for (int dy = -r; dy <= r; dy++) {
            int start = -r, color = 0;
            for (int dx = -r; dx <= r + 1; dx++) {
                int d = dx * dx + dy * dy;
                int now = 0;
                if (d <= r * r) {
                    double angle = Math.atan2(dx, -dy) / (Math.PI * 2);
                    if (angle < 0) angle += 1;
                    if (d > (r - 2) * (r - 2)) now = GOLD;
                    else if (d > inner * inner) now = angle < chance ? GREEN : RED;
                    else now = DARK;
                }
                if (now != color) {
                    if (color != 0) c.fill(cx + start, cy + dy, cx + dx, cy + dy + 1, color);
                    start = dx;
                    color = now;
                }
            }
        }
    }

    @Override
    protected void drawForeground(DrawContext c, int mx, int my) {
        c.drawCenteredTextWithShadow(textRenderer, Text.translatable("gui.luckytrade.title"), 128, 4, GOLD);
        c.drawTextWithShadow(textRenderer, Text.translatable("gui.luckytrade.stake"), 13, 23, GRAY);
        c.drawTextWithShadow(textRenderer, fmt(handler.stakeValue()), 13, 93, GOLD);
        if (handler.target() != null) c.drawTextWithShadow(textRenderer, "= " + fmt(handler.prizeValue()), GX, 129, GRAY);

        int result = handler.result();
        String text;
        int color = WHITE;
        if (handler.spinTicks() > 0) text = "...";
        else if (result != 0) {
            text = Text.translatable("gui.luckytrade.result" + result).getString();
            color = result == 1 ? 0xFFFF6B7D : result == 2 ? GREEN : GOLD;
        } else if (handler.target() == null) text = Text.translatable("gui.luckytrade.pick").getString();
        else if (handler.stakeValue() <= 0) text = Text.translatable("gui.luckytrade.put").getString();
        else if (handler.chance() <= 0) {
            text = Text.translatable("gui.luckytrade.low").getString();
            color = 0xFFFF6B7D;
        } else text = String.format(Locale.ROOT, "%.1f%%", handler.chance() * 100);
        c.drawCenteredTextWithShadow(textRenderer, text, CX, 103, color);
        // ставка намного дороже приза: лишнее сгорит
        if (result == 0 && handler.stakeValue() * 0.9 > handler.prizeValue() * 0.95 && handler.target() != null) {
            c.drawTextWithShadow(textRenderer, Text.translatable("gui.luckytrade.over"), 13, 105, 0xFFFF9F43);
        }
    }

    private static String fmt(double v) {
        return String.format(Locale.ROOT, v < 100 ? "◆ %.1f" : "◆ %.0f", v);
    }

    @Override
    public void render(DrawContext c, int mx, int my, float delta) {
        super.render(c, mx, my, delta);
        drawMouseoverTooltip(c, mx, my);
        Item item = itemAt(mx, my);
        if (item != null) c.drawItemTooltip(textRenderer, new ItemStack(item), mx, my);
    }

    private Item itemAt(double mx, double my) {
        if (!over(mx, my, GX, GY, COLS * 18, ROWS * 18)) return null;
        int index = (scroll + (int) (my - y - GY) / 18) * COLS + (int) (mx - x - GX) / 18;
        return index < shown.size() ? shown.get(index) : null;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (handler.spinTicks() == 0) {
            Item item = itemAt(mx, my);
            int id = -1;
            if (item != null) id = CasinoScreenHandler.SELECT + ItemValues.targets().indexOf(item);
            else if (over(mx, my, GX, 112, 14, 14)) id = CasinoScreenHandler.MINUS;
            else if (over(mx, my, GX + 40, 112, 14, 14)) id = CasinoScreenHandler.PLUS;
            else if (over(mx, my, GX + 55, 112, 18, 14)) id = CasinoScreenHandler.MAX;
            else if (over(mx, my, 80, 119, 80, 18)) id = CasinoScreenHandler.SPIN;
            if (id >= 0) {
                // на сервер отправляем напрямую, чтобы клиент не менял состояние сам
                client.interactionManager.clickButton(handler.syncId, id);
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        if (over(mx, my, GX, GY, COLS * 18, ROWS * 18)) {
            int max = Math.max(0, (shown.size() + COLS - 1) / COLS - ROWS);
            scroll = Math.max(0, Math.min(max, scroll - (int) Math.signum(v)));
            return true;
        }
        return super.mouseScrolled(mx, my, h, v);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (search.isFocused() && key != GLFW.GLFW_KEY_ESCAPE) {
            search.keyPressed(key, scan, mods);
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }
}

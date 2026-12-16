package atalass.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.List;

/** Меню клиента: слева категории, справа моды, описание и бинды. */
public class ClickGui extends Screen {
    private static final int BG = 0xE6050A0B;
    private static final int PANEL = 0xFF081012;
    private static final int BORDER = 0xFF12332F;
    private static final int ROW = 0xFF111B1E;
    private static final int ROW_HOVER = 0xFF16282A;
    private static final int SELECTED = 0xFF0D3B38;
    private static final int ACCENT = 0xFF19E6C8;
    private static final int TEXT = 0xFFD2F4EC;
    private static final int DIM = 0xFF7FA39B;

    private static final String BINDS_PAGE = "Бинды";

    private static String page = Registry.CATEGORIES[0];
    private static Module selected;

    private int scroll;
    private int contentHeight;
    private Bind listening;

    private record Hit(int x, int y, int w, int h, Runnable action, boolean scrolled) {
    }

    private final List<Hit> hits = new ArrayList<>();
    private int cx, cy, cw, ch; // область содержимого справа

    public ClickGui() {
        super(Component.literal("Atalass"));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ---------- отрисовка ----------

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        hits.clear();
        g.fill(0, 0, width, height, BG);

        int pw = Math.min(width - 40, 620);
        int ph = Math.min(height - 40, 340);
        int ox = (width - pw) / 2;
        int oy = (height - ph) / 2;
        int sbW = 130;

        box(g, ox, oy, sbW, ph, PANEL, BORDER);
        box(g, ox + sbW + 8, oy, pw - sbW - 8, ph, PANEL, BORDER);

        // сайдбар
        text(g, "Atalass", ox + 14, oy + 12, ACCENT);
        text(g, "Client v1.0", ox + 14, oy + 24, DIM);
        int y = oy + 46;
        text(g, "МОДУЛИ", ox + 14, y, DIM);
        y += 14;
        for (String cat : Registry.CATEGORIES) {
            y = sideItem(g, cat, ox + 8, y, sbW - 16, mx, my);
        }
        y += 8;
        text(g, "КЛИЕНТ", ox + 14, y, DIM);
        y += 14;
        sideItem(g, BINDS_PAGE, ox + 8, y, sbW - 16, mx, my);

        // содержимое
        cx = ox + sbW + 8 + 12;
        cy = oy + 12;
        cw = pw - sbW - 8 - 24;
        ch = ph - 24;
        g.enableScissor(cx, cy, cx + cw, cy + ch);
        int endY;
        if (BINDS_PAGE.equals(page)) {
            endY = drawBindsPage(g, mx, my);
        } else if (selected != null) {
            endY = drawDetail(g, mx, my, selected);
        } else {
            endY = drawModuleList(g, mx, my);
        }
        g.disableScissor();
        contentHeight = endY - (cy - scroll);
        scroll = Math.max(0, Math.min(scroll, Math.max(0, contentHeight - ch)));

        text(g, "Esc: закрыть", ox + 14, oy + ph - 16, DIM);
    }

    private int sideItem(GuiGraphics g, String label, int x, int y, int w, int mx, int my) {
        boolean active = label.equals(page);
        boolean hover = inside(mx, my, x, y, w, 20);
        g.fill(x, y, x + w, y + 20, active ? SELECTED : (hover ? ROW_HOVER : PANEL));
        g.fill(x + 6, y + 8, x + 10, y + 12, active ? ACCENT : DIM);
        text(g, label, x + 16, y + 6, active ? TEXT : DIM);
        hits.add(new Hit(x, y, w, 20, () -> {
            page = label;
            selected = null;
            scroll = 0;
            listening = null;
        }, false));
        return y + 24;
    }

    private int drawModuleList(GuiGraphics g, int mx, int my) {
        int y = cy - scroll;
        text(g, page, cx, y, TEXT);
        y += 18;
        for (Module m : Registry.MODULES) {
            if (!m.category.equals(page)) continue;
            boolean hover = inside(mx, my, cx, y, cw, 34) && inContent(mx, my);
            box(g, cx, y, cw, 34, hover ? ROW_HOVER : ROW, BORDER);
            text(g, m.name, cx + 10, y + 7, ACCENT);
            text(g, trim(m.shortDesc, cw - 20), cx + 10, y + 20, DIM);
            hits.add(new Hit(cx, y, cw, 34, () -> {
                selected = m;
                scroll = 0;
            }, true));
            y += 40;
        }
        return y;
    }

    private int drawDetail(GuiGraphics g, int mx, int my, Module m) {
        int y = cy - scroll;
        button(g, "< Назад", cx, y, 56, 16, mx, my, () -> {
            selected = null;
            scroll = 0;
            listening = null;
        });
        text(g, m.name, cx + 66, y + 4, ACCENT);
        y += 26;

        text(g, "Как пользоваться", cx, y, TEXT);
        y += 14;
        y = wrapped(g, m.howTo, cx, y, cw, DIM);
        y += 8;

        if (!m.commands.isEmpty()) {
            text(g, "Команды", cx, y, TEXT);
            y += 14;
            for (String c : m.commands) {
                box(g, cx, y, cw, 16, ROW, BORDER);
                text(g, trim(c, cw - 14), cx + 7, y + 4, DIM);
                y += 19;
            }
            y += 6;
        }

        if (m.open != null) {
            button(g, m.openLabel, cx, y, Math.min(cw, 190), 20, mx, my, m.open);
            y += 28;
        }

        if (!m.binds.isEmpty()) {
            text(g, "Бинды", cx, y, TEXT);
            y += 14;
            for (Bind b : m.binds) {
                y = bindRow(g, b, y, mx, my);
            }
        }
        return y + 4;
    }

    private int drawBindsPage(GuiGraphics g, int mx, int my) {
        int y = cy - scroll;
        text(g, "Бинды", cx, y, TEXT);
        y += 14;
        text(g, "Клик по клавише, затем нажми новую. Delete: убрать.", cx, y, DIM);
        y += 16;
        for (Bind b : Registry.allBinds()) {
            y = bindRow(g, b, y, mx, my);
        }
        return y + 4;
    }

    private int bindRow(GuiGraphics g, Bind b, int y, int mx, int my) {
        box(g, cx, y, cw, 24, ROW, BORDER);
        text(g, b.label, cx + 10, y + 8, TEXT);
        String name = listening == b ? "..." : keyName(b.get.getAsInt());
        int bw = Math.max(50, font.width(name) + 16);
        int bx = cx + cw - bw - 6;
        boolean hover = inside(mx, my, bx, y + 3, bw, 18) && inContent(mx, my);
        box(g, bx, y + 3, bw, 18, listening == b ? ACCENT : (hover ? SELECTED : PANEL), BORDER);
        text(g, name, bx + (bw - font.width(name)) / 2, y + 8, listening == b ? 0xFF03110F : ACCENT);
        hits.add(new Hit(bx, y + 3, bw, 18, () -> listening = b, true));
        return y + 28;
    }

    // ---------- ввод ----------

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x();
        double my = event.y();
        if (event.button() == 0) {
            for (int i = hits.size() - 1; i >= 0; i--) {
                Hit h = hits.get(i);
                if (inside((int) mx, (int) my, h.x, h.y, h.w, h.h) && (!h.scrolled || inContent((int) mx, (int) my))) {
                    h.action.run();
                    return true;
                }
            }
        }
        listening = null;
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
        scroll = Math.max(0, scroll - (int) (scrollY * 16));
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (listening != null) {
            int key = event.key();
            if (key == InputConstants.KEY_ESCAPE) {
                listening = null;
            } else {
                int code = key == InputConstants.KEY_DELETE || key == InputConstants.KEY_BACKSPACE ? 0 : key;
                listening.set.accept(code);
                listening = null;
            }
            return true;
        }
        return super.keyPressed(event);
    }

    // ---------- рисование мелочей ----------

    private void button(GuiGraphics g, String label, int x, int y, int w, int h, int mx, int my, Runnable action) {
        boolean hover = inside(mx, my, x, y, w, h) && inContent(mx, my);
        box(g, x, y, w, h, hover ? SELECTED : ROW, hover ? ACCENT : BORDER);
        text(g, label, x + (w - font.width(label)) / 2, y + (h - 8) / 2, ACCENT);
        hits.add(new Hit(x, y, w, h, action, true));
    }

    private int wrapped(GuiGraphics g, String s, int x, int y, int w, int color) {
        for (FormattedCharSequence line : font.split(Component.literal(s), w)) {
            g.drawString(font, line, x, y, color, false);
            y += 11;
        }
        return y;
    }

    private void box(GuiGraphics g, int x, int y, int w, int h, int fill, int border) {
        g.fill(x, y, x + w, y + h, border);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, fill);
    }

    private void text(GuiGraphics g, String s, int x, int y, int color) {
        g.drawString(font, s, x, y, color, false);
    }

    private String trim(String s, int maxWidth) {
        if (font.width(s) <= maxWidth) return s;
        return font.plainSubstrByWidth(s, maxWidth - font.width("...")) + "...";
    }

    private boolean inContent(int mx, int my) {
        return inside(mx, my, cx, cy, cw, ch);
    }

    private static boolean inside(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private static String keyName(int code) {
        if (code <= 0) return "нет";
        return InputConstants.Type.KEYSYM.getOrCreate(code).getDisplayName().getString();
    }
}

package net.Utilis.client.sound;

import net.Utilis.client.UtilisText;
import net.minecraft.client.audio.ISound;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * "Individual Sounds": a volume slider (0-200 %) for every sound of the game, with search, a "changed only" filter,
 * a preview button and a reset button per sound. Opened from the vanilla sound options.
 */
public class GuiSoundVolumes extends GuiScreen {

    private static final int ROW = 22;
    private static final int BTN = 18;
    private static final int TOP = 44;

    private static final int ID_DONE = 0;
    private static final int ID_FILTER = 1;
    private static final int ID_RESET_ALL = 2;

    private final GuiScreen parent;
    private List<String> all = new ArrayList<String>();
    private final List<String> shown = new ArrayList<String>();
    private GuiTextField field;
    private GuiButton filterButton;
    private GuiButton resetAllButton;
    private String builtQuery;
    private boolean onlyModified;
    private int scroll;
    private String dragSound;
    private boolean dragScroll;
    private int confirmTicks;
    private ISound previewSound;

    private int lw, left, listBottom, sliderX, sliderW, playX, resetX, labelW;

    public GuiSoundVolumes(GuiScreen parent) {
        this.parent = parent;
    }

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        all = SoundVolumes.allSounds();
        buttonList.clear();
        layout();
        String old = field == null ? "" : field.getText();
        field = new GuiTextField(10, mc.fontRenderer, left, 17, lw - 116, 18);
        field.setMaxStringLength(100);
        field.setFocused(true);
        field.setText(old);
        filterButton = new GuiButton(ID_FILTER, left + lw - 110, 16, 110, 20, "");
        resetAllButton = new GuiButton(ID_RESET_ALL, left, height - 26, 110, 20, "");
        buttonList.add(filterButton);
        buttonList.add(resetAllButton);
        buttonList.add(new GuiButton(ID_DONE, left + lw - 110, height - 26, 110, 20, UtilisText.format("utilis.sound.done")));
        updateLabels();
        builtQuery = null;
    }

    private void layout() {
        lw = Math.min(width - 16, 360);
        left = (width - lw) / 2;
        listBottom = height - 32;
        sliderW = lw < 260 ? 80 : 110;
        int right = left + lw - 8;
        resetX = right - BTN;
        playX = resetX - 4 - BTN;
        sliderX = playX - 4 - sliderW;
        labelW = Math.max(40, sliderX - 4 - (left + 4));
    }

    private void updateLabels() {
        filterButton.displayString = UtilisText.format(onlyModified ? "utilis.sound.filter_on" : "utilis.sound.filter_off");
        resetAllButton.displayString = UtilisText.format(confirmTicks > 0 ? "utilis.sound.reset_confirm" : "utilis.sound.reset_all");
        resetAllButton.enabled = SoundVolumes.modifiedCount() > 0;
    }

    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
        stopPreview();
        SoundVolumes.save();
    }

    @Override
    public void updateScreen() {
        if (field != null) {
            field.updateCursorCounter();
        }
        if (confirmTicks > 0 && --confirmTicks == 0) {
            updateLabels();
        }
    }

    // ------------------------------------------------------------------ model

    private void rebuild() {
        String query = field.getText();
        builtQuery = query;
        String[] terms = query.toLowerCase(Locale.ROOT).trim().split("\\s+");
        shown.clear();
        for (String id : all) {
            if (onlyModified && !SoundVolumes.isModified(id)) {
                continue;
            }
            boolean ok = true;
            for (String t : terms) {
                if (!t.isEmpty() && !id.contains(t)) {
                    ok = false;
                    break;
                }
            }
            if (ok) {
                shown.add(id);
            }
        }
        scroll = clampScroll(scroll);
    }

    private int viewHeight() {
        return listBottom - TOP;
    }

    private int maxScroll() {
        return Math.max(0, shown.size() * ROW - viewHeight());
    }

    private int clampScroll(int s) {
        return Math.max(0, Math.min(maxScroll(), s));
    }

    private static String display(String id) {
        return id.startsWith("minecraft:") ? id.substring(10) : id;
    }

    private int rowAt(int y) {
        if (y < TOP || y >= listBottom) {
            return -1;
        }
        int i = (y - TOP + scroll) / ROW;
        return i >= 0 && i < shown.size() ? i : -1;
    }

    private int valueAt(int mouseX) {
        float f = (mouseX - (sliderX + 1)) / (float) (sliderW - 2);
        float raw = f * SoundVolumes.MAX;
        int step = isShiftKeyDown() ? 1 : 5;
        int v = Math.round(raw / step) * step;
        return Math.max(SoundVolumes.MIN, Math.min(SoundVolumes.MAX, v));
    }

    // ------------------------------------------------------------------ input

    @Override
    protected void keyTyped(char c, int code) throws IOException {
        if (code == Keyboard.KEY_ESCAPE) {
            mc.displayGuiScreen(parent);
            return;
        }
        if (code == Keyboard.KEY_RETURN || code == Keyboard.KEY_NUMPADENTER) {
            return;
        }
        if (code == Keyboard.KEY_PRIOR) {
            scroll = clampScroll(scroll - viewHeight());
        } else if (code == Keyboard.KEY_NEXT) {
            scroll = clampScroll(scroll + viewHeight());
        } else {
            field.textboxKeyTyped(c, code);
        }
    }

    @Override
    protected void mouseClicked(int mx, int my, int button) throws IOException {
        super.mouseClicked(mx, my, button);
        field.mouseClicked(mx, my, button);
        if (button != 0 && button != 1) {
            return;
        }
        if (maxScroll() > 0 && button == 0 && mx >= left + lw - 6 && mx < left + lw && my >= TOP && my < listBottom) {
            dragScroll = true;
            scrollTo(my);
            return;
        }
        int i = rowAt(my);
        if (i < 0) {
            return;
        }
        String id = shown.get(i);
        boolean onSlider = mx >= sliderX && mx < sliderX + sliderW;
        if (onSlider && button == 0) {
            dragSound = id;
            SoundVolumes.set(id, valueAt(mx));
        } else if (onSlider || (button == 0 && mx >= resetX && mx < resetX + BTN)) {
            SoundVolumes.set(id, SoundVolumes.DEFAULT);
            SoundVolumes.save();
            updateLabels();
        } else if (button == 0 && mx >= playX && mx < playX + BTN) {
            preview(id);
        }
    }

    private void scrollTo(int my) {
        int view = viewHeight();
        int content = Math.max(1, shown.size() * ROW);
        int thumb = Math.max(16, view * view / content);
        float f = (my - TOP - thumb / 2f) / Math.max(1f, view - thumb);
        scroll = clampScroll(Math.round(f * maxScroll()));
    }

    @Override
    protected void mouseClickMove(int mx, int my, int button, long time) {
        if (dragSound != null) {
            SoundVolumes.set(dragSound, valueAt(mx));
        } else if (dragScroll) {
            scrollTo(my);
        }
    }

    @Override
    protected void mouseReleased(int mx, int my, int state) {
        super.mouseReleased(mx, my, state);
        if (dragSound != null) {
            dragSound = null;
            SoundVolumes.save();
            updateLabels();
        }
        dragScroll = false;
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int d = Mouse.getEventDWheel();
        if (d != 0) {
            scroll = clampScroll(scroll + (d > 0 ? -2 : 2) * ROW);
        }
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        switch (button.id) {
            case ID_DONE:
                mc.displayGuiScreen(parent);
                break;
            case ID_FILTER:
                onlyModified = !onlyModified;
                builtQuery = null;
                scroll = 0;
                updateLabels();
                break;
            case ID_RESET_ALL:
                if (confirmTicks > 0) {
                    confirmTicks = 0;
                    SoundVolumes.resetAll();
                    builtQuery = null;
                } else {
                    confirmTicks = 100;
                }
                updateLabels();
                break;
            default:
                break;
        }
    }

    private void preview(String id) {
        try {
            stopPreview();
            previewSound = PositionedSoundRecord.getMasterRecord(new SoundEvent(new ResourceLocation(id)), 1.0F);
            mc.getSoundHandler().playSound(previewSound);
        } catch (RuntimeException ignored) {
            // an id the game cannot play
        }
    }

    /** The preview must not outlive the screen (or the next preview). */
    private void stopPreview() {
        if (previewSound != null) {
            try {
                mc.getSoundHandler().stopSound(previewSound);
            } catch (RuntimeException ignored) {
                // nothing to stop
            }
            previewSound = null;
        }
    }

    // ------------------------------------------------------------------ drawing

    @Override
    public void drawScreen(int mx, int my, float partial) {
        layout();
        field.x = left;
        field.width = lw - 116;
        if (!field.getText().equals(builtQuery)) {
            rebuild();
        }
        drawDefaultBackground();
        FontRenderer fr = mc.fontRenderer;

        String tooltip = null;
        int hoverRow = (dragSound == null && !dragScroll) ? rowAt(my) : -1;
        int first = Math.max(0, scroll / ROW);
        for (int i = first; i < shown.size(); i++) {
            int y = TOP + i * ROW - scroll;
            if (y >= listBottom) {
                break;
            }
            String id = shown.get(i);
            int pct = SoundVolumes.get(id);
            boolean modified = SoundVolumes.isModified(id);
            if (i == hoverRow) {
                Gui.drawRect(left, y, left + lw - 8, y + ROW, 0x30FFFFFF);
            }
            int color = pct == 0 ? 0xFFFF5555 : modified ? 0xFFFFFF55 : 0xFFFFFFFF;
            fr.drawStringWithShadow(fr.trimStringToWidth(display(id), labelW), left + 4, y + 7, color);
            drawSlider(fr, y + 4, pct);
            drawSmallButton(fr, playX, y + 2, ">", i == hoverRow && mx >= playX && mx < playX + BTN, true);
            drawSmallButton(fr, resetX, y + 2, "R", i == hoverRow && mx >= resetX && mx < resetX + BTN, modified);
            if (i == hoverRow) {
                if (mx >= playX && mx < playX + BTN) {
                    tooltip = UtilisText.format("utilis.sound.play");
                } else if (mx >= resetX && mx < resetX + BTN) {
                    tooltip = UtilisText.format("utilis.sound.reset");
                } else if (mx >= sliderX && mx < sliderX + sliderW) {
                    tooltip = id;
                }
            }
        }
        if (shown.isEmpty()) {
            fr.drawStringWithShadow(UtilisText.format("utilis.sound.none"), left + 4, TOP + 8, 0xFF808080);
        }
        // cover what the rows draw above and below the list
        Gui.drawRect(0, 0, width, TOP - 1, 0xFF181818);
        Gui.drawRect(0, TOP - 1, width, TOP, 0xFF000000);
        Gui.drawRect(0, listBottom, width, listBottom + 1, 0xFF000000);
        Gui.drawRect(0, listBottom + 1, width, height, 0xFF181818);
        drawScrollbar();

        drawCenteredString(fr, UtilisText.format("utilis.sound.title", shown.size()), width / 2, 4, 0xFFFFFFFF);
        field.drawTextBox();
        if (field.getText().isEmpty()) {
            fr.drawStringWithShadow(UtilisText.format("utilis.sound.hint"), field.x + 4, field.y + 5, 0xFF808080);
        }
        super.drawScreen(mx, my, partial);
        if (tooltip != null) {
            drawHoveringText(Collections.singletonList(tooltip), mx, my);
        }
    }

    private void drawSlider(FontRenderer fr, int y, int pct) {
        int h = ROW - 8;
        Gui.drawRect(sliderX, y, sliderX + sliderW, y + h, 0xFF8C8C8C);
        Gui.drawRect(sliderX + 1, y + 1, sliderX + sliderW - 1, y + h - 1, 0xFF000000);
        int inner = sliderW - 2;
        int fill = inner * pct / SoundVolumes.MAX;
        if (fill > 0) {
            int c = pct > 100 ? 0xFFC98A2B : 0xFF4C8C3C;
            Gui.drawRect(sliderX + 1, y + 1, sliderX + 1 + fill, y + h - 1, c);
        }
        int mark = sliderX + 1 + inner / 2;
        Gui.drawRect(mark, y + 1, mark + 1, y + h - 1, 0x90FFFFFF);
        String t = pct == 0 ? UtilisText.format("utilis.sound.muted") : pct + "%";
        fr.drawStringWithShadow(t, sliderX + (sliderW - fr.getStringWidth(t)) / 2, y + (h - 8) / 2, 0xFFFFFFFF);
    }

    private void drawSmallButton(FontRenderer fr, int x, int y, String label, boolean hover, boolean enabled) {
        Gui.drawRect(x, y, x + BTN, y + BTN, enabled ? (hover ? 0xFFFFFFFF : 0xFF8C8C8C) : 0xFF404040);
        Gui.drawRect(x + 1, y + 1, x + BTN - 1, y + BTN - 1, hover && enabled ? 0xFF4A4A6A : 0xFF202020);
        fr.drawStringWithShadow(label, x + (BTN - fr.getStringWidth(label)) / 2, y + (BTN - 8) / 2,
                enabled ? 0xFFFFFFFF : 0xFF707070);
    }

    private void drawScrollbar() {
        int max = maxScroll();
        if (max <= 0) {
            return;
        }
        int view = viewHeight();
        int content = shown.size() * ROW;
        int thumb = Math.max(16, view * view / content);
        int y = TOP + (int) ((long) (view - thumb) * scroll / max);
        int x = left + lw - 5;
        Gui.drawRect(x, TOP, x + 4, listBottom, 0xFF000000);
        Gui.drawRect(x, y, x + 4, y + thumb, dragScroll ? 0xFFFFFFFF : 0xFF8C8C8C);
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }
}

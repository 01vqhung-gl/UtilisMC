package net.Utilis.client.chat;

import net.Utilis.client.UtilisConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.resources.I18n;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.lwjgl.input.Keyboard;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Search through the saved chat history, for one open chat screen.
 * <p>
 * Ctrl+F opens a search bar at the top and a panel with every matching message (all words must appear, case does not
 * matter). The wheel or Page Up / Page Down scroll, a click copies the message text, Escape or Ctrl+F closes it.
 */
public final class ChatSearch {

    private static final int ROW = 10;
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("MM-dd HH:mm");

    private static final class Line {
        final String text;
        final int entry;

        Line(String text, int entry) {
            this.text = text;
            this.entry = entry;
        }
    }

    private final Minecraft mc = Minecraft.getMinecraft();
    private final List<Line> lines = new ArrayList<Line>();
    private GuiTextField field;
    private boolean active;
    private String builtQuery;
    private int builtVersion = -1;
    private int builtWidth = -1;
    private int matches;
    private int scroll;
    private int panelX0, panelY0, panelX1, panelY1;
    private int copiedEntry = -1;
    private long copiedUntil;
    private List<ChatHistory.Entry> source = new ArrayList<ChatHistory.Entry>();

    /** The search shown right now; the chat lines behind it are hidden. */
    private static ChatSearch current;

    /** True while the search panel is open and the chat lines behind it must not be drawn. */
    public static boolean hidingChat() {
        return current != null && current.active && UtilisConfig.INSTANCE.chatSearchHideChat
                && Minecraft.getMinecraft().currentScreen instanceof GuiChat;
    }

    /** Hides the normal chat lines while the search panel is open. */
    public static final class Events {
        @SubscribeEvent
        public void onOverlay(RenderGameOverlayEvent.Pre event) {
            if (event.getType() == RenderGameOverlayEvent.ElementType.CHAT && hidingChat()) {
                event.setCanceled(true);
            }
        }
    }

    public static boolean enabled() {
        return UtilisConfig.INSTANCE.chatHistory && UtilisConfig.INSTANCE.chatSearch;
    }

    public boolean isActive() {
        return active;
    }

    private void open() {
        FontRenderer fr = mc.fontRenderer;
        field = new GuiTextField(1, fr, 4, 4, 200, 12);
        field.setMaxStringLength(100);
        field.setFocused(true);
        active = true;
        current = this;
        scroll = 0;
        builtQuery = null;
    }

    private void close() {
        active = false;
        field = null;
        if (current == this) {
            current = null;
        }
    }

    public void tick() {
        if (active && field != null) {
            field.updateCursorCounter();
        }
    }

    // ------------------------------------------------------------------ input

    /** Called before the chat screen handles a key. Returns true when the key was used here. */
    public boolean keyTyped(char c, int code) {
        if (!enabled()) {
            if (active) {
                close();
            }
            return false;
        }
        if (code == Keyboard.KEY_F && GuiScreen.isCtrlKeyDown()) {
            if (active) {
                close();
            } else {
                open();
            }
            return true;
        }
        if (!active) {
            return false;
        }
        switch (code) {
            case Keyboard.KEY_ESCAPE:
                close();
                return true;
            case Keyboard.KEY_RETURN:
            case Keyboard.KEY_NUMPADENTER:
                return true;
            case Keyboard.KEY_PRIOR:
                scroll += page();
                return true;
            case Keyboard.KEY_NEXT:
                scroll = Math.max(0, scroll - page());
                return true;
            default:
                field.textboxKeyTyped(c, code);
                scroll = 0;
                return true;
        }
    }

    private int page() {
        return Math.max(1, (panelY1 - panelY0) / ROW - 2);
    }

    public boolean mouseClicked(int x, int y, int button) {
        if (!active) {
            return false;
        }
        if (field != null) {
            field.mouseClicked(x, y, button);
        }
        if (button == 0 && x >= panelX0 && x < panelX1 && y >= panelY0 && y < panelY1) {
            Line l = lineAt(y);
            if (l != null) {
                ChatHistory.Entry e = source.get(l.entry);
                GuiScreen.setClipboardString(e.plain());
                copiedEntry = l.entry;
                copiedUntil = System.currentTimeMillis() + 1500L;
            }
        }
        return true;
    }

    public boolean wheel(int delta) {
        if (!active) {
            return false;
        }
        scroll = Math.max(0, scroll + (delta > 0 ? 3 : -3));
        return true;
    }

    // ------------------------------------------------------------------ model

    private void rebuild(int wrapWidth) {
        String query = field.getText();
        builtQuery = query;
        builtVersion = ChatHistory.version();
        builtWidth = wrapWidth;
        source = ChatHistory.entries();
        String[] terms = query.toLowerCase(Locale.ROOT).trim().split("\\s+");
        FontRenderer fr = mc.fontRenderer;
        lines.clear();
        matches = 0;
        LocalDate today = LocalDate.now();
        ZoneId zone = ZoneId.systemDefault();
        for (int i = 0; i < source.size(); i++) {
            ChatHistory.Entry e = source.get(i);
            if (!matchesAll(e.lower(), terms)) {
                continue;
            }
            matches++;
            LocalDateTime t = LocalDateTime.ofInstant(Instant.ofEpochMilli(e.time), zone);
            String stamp = t.toLocalDate().equals(today) ? TIME.format(t) : DATE_TIME.format(t);
            String text = "§7[" + stamp + "]§r " + e.component.getFormattedText();
            for (Object o : fr.listFormattedStringToWidth(text, wrapWidth)) {
                lines.add(new Line((String) o, i));
            }
        }
    }

    private static boolean matchesAll(String text, String[] terms) {
        for (String term : terms) {
            if (!term.isEmpty() && !text.contains(term)) {
                return false;
            }
        }
        return true;
    }

    private Line lineAt(int y) {
        int rows = (panelY1 - panelY0 - 4) / ROW;
        int i = Math.floorDiv(panelY1 - 3 - y, ROW);
        if (i < 0 || i >= rows) {
            return null;
        }
        int idx = lines.size() - 1 - scroll - i;
        return idx >= 0 && idx < lines.size() ? lines.get(idx) : null;
    }

    // ------------------------------------------------------------------ drawing

    public void render(int mx, int my, int width, int height) {
        if (!active || field == null) {
            return;
        }
        FontRenderer fr = mc.fontRenderer;
        String count = I18n.format("utilis.chat.search.count", matches);
        int countW = fr.getStringWidth(count);
        field.x = 4;
        field.y = 4;
        field.width = Math.max(60, Math.min(300, width - 20 - countW));
        field.height = 12;

        panelX0 = 2;
        panelY0 = 20;
        panelX1 = width - 2;
        panelY1 = height - 18;
        int wrap = Math.max(40, panelX1 - panelX0 - 8);
        if (!field.getText().equals(builtQuery) || builtVersion != ChatHistory.version() || builtWidth != wrap) {
            rebuild(wrap);
        }

        field.drawTextBox();
        if (field.getText().isEmpty()) {
            fr.drawStringWithShadow(I18n.format("utilis.chat.search.hint"), field.x + 4, field.y + 2, 0xFF808080);
        }
        boolean copied = System.currentTimeMillis() < copiedUntil;
        String right = copied ? "§a" + I18n.format("utilis.chat.search.copied") : "§7" + count;
        fr.drawStringWithShadow(right, field.x + field.width + 8, field.y + 2, 0xFFFFFFFF);

        if (panelY1 - panelY0 < 3 * ROW) {
            return;
        }
        int alpha = Math.max(0, Math.min(100, UtilisConfig.INSTANCE.chatSearchDim)) * 255 / 100;
        Gui.drawRect(panelX0, panelY0, panelX1, panelY1, alpha << 24);
        int rows = (panelY1 - panelY0 - 4) / ROW;
        int total = lines.size();
        scroll = Math.max(0, Math.min(scroll, Math.max(0, total - rows)));

        Line hover = null;
        if (mx >= panelX0 && mx < panelX1 && my >= panelY0 && my < panelY1) {
            hover = lineAt(my);
        }
        for (int i = 0; i < rows; i++) {
            int idx = total - 1 - scroll - i;
            if (idx < 0) {
                break;
            }
            Line l = lines.get(idx);
            int y = panelY1 - 12 - i * ROW;
            if (hover != null && l.entry == hover.entry) {
                Gui.drawRect(panelX0 + 1, y - 1, panelX1 - 1, y + ROW - 1, 0x40FFFFFF);
            } else if (l.entry == copiedEntry && copied) {
                Gui.drawRect(panelX0 + 1, y - 1, panelX1 - 1, y + ROW - 1, 0x4055FF55);
            }
            fr.drawStringWithShadow(l.text, panelX0 + 4, y, 0xFFFFFFFF);
        }
        if (total == 0) {
            String none = I18n.format("utilis.chat.search.none");
            fr.drawStringWithShadow(none, panelX0 + 4, panelY1 - 12, 0xFF808080);
        }
        if (scroll + rows < total) {
            Gui.drawRect(panelX0, panelY0, panelX1, panelY0 + 1, 0xFFFFFFFF);
        }
        if (scroll > 0) {
            Gui.drawRect(panelX0, panelY1 - 1, panelX1, panelY1, 0xFFFFFFFF);
        }
    }
}

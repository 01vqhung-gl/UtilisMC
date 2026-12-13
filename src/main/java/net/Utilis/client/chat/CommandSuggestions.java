package net.Utilis.client.chat;

import net.Utilis.client.UtilisConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.network.play.client.CPacketTabComplete;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.client.ClientCommandHandler;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Command suggestions like modern Minecraft, for one open chat screen.
 * <p>
 * While the text starts with "/", every change sends a tab-completion request to the server (and to Forge's client
 * commands, like vanilla's Tab does). The answer is shown as a small list above the input line: Up/Down (or the mouse
 * wheel) move the selection, Tab or a click inserts it, Escape hides the list. The server's answer is taken away from
 * vanilla, so Tab no longer prints every match into the chat history.
 */
public final class CommandSuggestions {

    private static final int ROW = 12;
    private static final int KEY_ESC = 1;
    private static final int KEY_TAB = 15;
    private static final int KEY_UP = 200;
    private static final int KEY_DOWN = 208;

    private static final class Request {
        final String prefix;
        final String[] client;

        Request(String prefix, String[] client) {
            this.prefix = prefix;
            this.client = client;
        }
    }

    private final Minecraft mc = Minecraft.getMinecraft();
    private final GuiTextField input;
    private final Deque<Request> pending = new ArrayDeque<Request>();
    private final List<String> list = new ArrayList<String>();
    private final List<String> shown = new ArrayList<String>();

    /** Text up to the cursor that {@link #list} was made for. */
    private String listPrefix = "";
    private int listWidth;
    private int selected;
    private int scroll;
    private String lastText;
    private int lastCursor = -1;
    /** Escape pressed: no list until the text changes. */
    private boolean hidden;
    /** The text came from the sent-message history (Up/Down): no list until the user edits it. */
    private boolean suppress;
    private int boxX, boxY, boxW, boxH;
    private int mouseX = -1, mouseY = -1;

    public CommandSuggestions(GuiTextField input) {
        this.input = input;
    }

    public static boolean enabled() {
        return UtilisConfig.INSTANCE.chatSuggest;
    }

    private boolean isCommand() {
        return input.getText().startsWith("/");
    }

    private boolean active() {
        return enabled() && !hidden && !suppress && !list.isEmpty() && isCommand();
    }

    // ------------------------------------------------------------------ input

    /** Called before vanilla handles a key. Returns true when the key was used here. */
    public boolean keyTyped(int code) {
        if (!enabled() || !isCommand()) {
            return false;
        }
        boolean on = active();
        switch (code) {
            case KEY_TAB:
                if (on && listPrefix.equals(prefix())) {
                    apply(selected);
                } else {
                    suppress = false;
                    hidden = false;
                    request(true);
                }
                return true;
            case KEY_UP:
                if (on) {
                    move(-1);
                    return true;
                }
                return false;
            case KEY_DOWN:
                if (on) {
                    move(1);
                    return true;
                }
                return false;
            case KEY_ESC:
                if (on) {
                    hidden = true;
                    return true;
                }
                return false;
            default:
                return false;
        }
    }

    /** Called after vanilla handled a key (typing, history, cursor keys...). */
    public void afterKey(int code) {
        if (code == KEY_UP || code == KEY_DOWN) {
            // vanilla moved through the sent-message history
            suppress = true;
            snapshot();
            list.clear();
            shown.clear();
            return;
        }
        update();
    }

    /** Looks at the input line and asks for new suggestions when text or cursor changed. */
    public void update() {
        String text = input.getText();
        int cursor = input.getCursorPosition();
        if (text.equals(lastText) && cursor == lastCursor) {
            return;
        }
        boolean textChanged = !text.equals(lastText);
        lastText = text;
        lastCursor = cursor;
        if (textChanged) {
            hidden = false;
            suppress = false;
        }
        if (!enabled() || hidden || suppress || !isCommand() || !prefix().startsWith("/")) {
            list.clear();
            shown.clear();
            return;
        }
        request(false);
    }

    private void snapshot() {
        lastText = input.getText();
        lastCursor = input.getCursorPosition();
    }

    private String prefix() {
        String t = input.getText();
        int c = Math.max(0, Math.min(input.getCursorPosition(), t.length()));
        return t.substring(0, c);
    }

    private void request(boolean force) {
        if (mc.player == null || mc.player.connection == null) {
            return;
        }
        String prefix = prefix();
        if (!prefix.startsWith("/")) {
            return;
        }
        if (pending.size() > 16) {
            pending.clear();
        }
        // Forge's client-side commands (same call vanilla's Tab makes)
        ClientCommandHandler.instance.autoComplete(prefix);
        String[] client = ClientCommandHandler.instance.latestAutoComplete;
        pending.add(new Request(prefix, client));
        BlockPos target = null;
        if (mc.objectMouseOver != null && mc.objectMouseOver.typeOfHit == RayTraceResult.Type.BLOCK) {
            target = mc.objectMouseOver.getBlockPos();
        }
        mc.player.connection.sendPacket(new CPacketTabComplete(prefix, target, false));
    }

    /**
     * The server's answer. Returns true when it belongs to a request made here (vanilla must not see it).
     */
    public boolean onResponse(String[] server) {
        Request r = pending.poll();
        if (r == null) {
            return false;
        }
        if (!pending.isEmpty() || !enabled() || hidden || suppress || !r.prefix.equals(prefix())) {
            return true; // outdated: a newer answer follows
        }
        Set<String> all = new LinkedHashSet<String>();
        if (r.client != null) {
            add(all, r.client);
        }
        if (server != null) {
            add(all, server);
        }
        List<String> sorted = new ArrayList<String>(all);
        Collections.sort(sorted, new Comparator<String>() {
            @Override
            public int compare(String a, String b) {
                return strip(a).compareToIgnoreCase(strip(b));
            }
        });
        int start = r.prefix.lastIndexOf(' ') + 1;
        String partial = r.prefix.substring(start);
        list.clear();
        shown.clear();
        if (!(sorted.size() == 1 && sorted.get(0).equals(partial))) {
            list.addAll(sorted);
        }
        FontRenderer fr = mc.fontRenderer;
        listWidth = 0;
        for (String s : list) {
            String d = start == 0 && s.startsWith("/") ? s.substring(1) : s;
            shown.add(d);
            listWidth = Math.max(listWidth, fr.getStringWidth(d));
        }
        listPrefix = r.prefix;
        selected = 0;
        scroll = 0;
        return true;
    }

    private static void add(Set<String> out, String[] src) {
        for (String s : src) {
            String t = strip(s);
            if (!t.isEmpty()) {
                out.add(t);
            }
        }
    }

    private static String strip(String s) {
        return TextFormatting.getTextWithoutFormattingCodes(s);
    }

    private void move(int d) {
        int n = list.size();
        if (n == 0) {
            return;
        }
        selected = ((selected + d) % n + n) % n;
        fixScroll();
    }

    private int rows() {
        return Math.min(list.size(), UtilisConfig.INSTANCE.chatSuggestRows);
    }

    private void fixScroll() {
        int rows = rows();
        if (selected < scroll) {
            scroll = selected;
        } else if (selected >= scroll + rows) {
            scroll = selected - rows + 1;
        }
        scroll = Math.max(0, Math.min(scroll, list.size() - rows));
    }

    private void apply(int index) {
        if (index < 0 || index >= list.size()) {
            return;
        }
        String sug = list.get(index);
        int cursor = input.getCursorPosition();
        int start = prefix().lastIndexOf(' ') + 1;
        input.deleteFromCursor(start - cursor);
        input.writeText(sug);
        update();
    }

    // ------------------------------------------------------------------ mouse

    private boolean inside(int x, int y) {
        return x >= boxX - 1 && x <= boxX + boxW + 1 && y >= boxY && y < boxY + boxH;
    }

    public boolean mouseClicked(int x, int y, int button) {
        if (button != 0 || !active() || !inside(x, y)) {
            return false;
        }
        int idx = scroll + (y - boxY) / ROW;
        if (idx >= 0 && idx < list.size() && (y - boxY) / ROW < rows()) {
            selected = idx;
            if (listPrefix.equals(prefix())) {
                apply(idx);
            }
        }
        return true;
    }

    public boolean wheel(int delta, int x, int y) {
        if (delta == 0 || !active() || !inside(x, y)) {
            return false;
        }
        move(delta > 0 ? -1 : 1);
        return true;
    }

    // ------------------------------------------------------------------ drawing

    public void render(int mx, int my, int width, int height) {
        if (!active()) {
            return;
        }
        FontRenderer fr = mc.fontRenderer;
        int rows = rows();
        int n = list.size();
        if (rows <= 0 || shown.size() != n) {
            return;
        }
        fixScroll();
        int start = prefix().lastIndexOf(' ') + 1;
        String text = input.getText();
        boxW = listWidth + 1;
        boxH = rows * ROW;
        boxX = Math.max(1, Math.min(4 + fr.getStringWidth(text.substring(0, Math.min(start, text.length()))),
                width - boxW - 2));
        boxY = Math.max(0, height - 15 - boxH);

        if (mx != mouseX || my != mouseY) {
            mouseX = mx;
            mouseY = my;
            if (inside(mx, my)) {
                int row = (my - boxY) / ROW;
                if (row >= 0 && row < rows) {
                    selected = scroll + row;
                }
            }
        }

        Gui.drawRect(boxX - 1, boxY, boxX + boxW + 1, boxY + boxH, 0xD0000000);
        for (int i = 0; i < rows; i++) {
            int idx = scroll + i;
            int color = idx == selected ? 0xFFFFFF00 : 0xFFAAAAAA;
            fr.drawStringWithShadow(shown.get(idx), boxX, boxY + 2 + i * ROW, color);
        }
        if (scroll > 0) {
            Gui.drawRect(boxX - 1, boxY, boxX + boxW + 1, boxY + 1, 0xFFFFFFFF);
        }
        if (scroll + rows < n) {
            Gui.drawRect(boxX - 1, boxY + boxH - 1, boxX + boxW + 1, boxY + boxH, 0xFFFFFFFF);
        }

        if (UtilisConfig.INSTANCE.chatGhost && input.getCursorPosition() == text.length()) {
            String partial = text.substring(start);
            String sug = list.get(selected);
            if (sug.length() > partial.length() && sug.regionMatches(true, 0, partial, 0, partial.length())) {
                int gx = 4 + fr.getStringWidth(text);
                if (gx < width - 8) {
                    fr.drawStringWithShadow(sug.substring(partial.length()), gx, height - 12, 0xFF808080);
                }
            }
        }
    }
}

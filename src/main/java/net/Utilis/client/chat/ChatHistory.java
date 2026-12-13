package net.Utilis.client.chat;

import net.Utilis.Reference;
import net.Utilis.UtilisLog;
import net.Utilis.client.UtilisConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.gui.GuiNewChat;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.Style;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.network.FMLNetworkEvent;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Chat history that survives leaving a world or server (and restarting the game).
 * <p>
 * Every message the chat receives is remembered and appended to {@code <.minecraft>/utilis/chat_history.log}, one line
 * per message: {@code <epoch millis> TAB <JSON text component>}. When you join a world or server the chat is filled
 * again with the saved messages, followed by a thin separator line. The same list feeds the chat search.
 */
public final class ChatHistory {

    /** One remembered message. */
    public static final class Entry {
        public final long time;
        public final ITextComponent component;
        private String plain;
        private String lower;

        Entry(long time, ITextComponent component) {
            this.time = time;
            this.component = component;
        }

        /** The text without formatting codes. */
        public String plain() {
            if (plain == null) {
                String t;
                try {
                    t = component.getUnformattedText();
                } catch (RuntimeException e) {
                    t = "";
                }
                plain = TextFormatting.getTextWithoutFormattingCodes(t);
                if (plain == null) {
                    plain = "";
                }
            }
            return plain;
        }

        public String lower() {
            if (lower == null) {
                lower = plain().toLowerCase(Locale.ROOT);
            }
            return lower;
        }
    }

    private static final List<Entry> ENTRIES = new ArrayList<Entry>();
    private static File file;
    private static boolean loaded;
    private static boolean restored;
    private static boolean restoring;
    private static boolean ioFailed;
    private static int fileLines;
    private static int version;

    private ChatHistory() {
    }

    public static void register() {
        MinecraftForge.EVENT_BUS.register(new ChatHistory.Events());
        MinecraftForge.EVENT_BUS.register(new ChatSearch.Events());
    }

    public static boolean enabled() {
        return UtilisConfig.INSTANCE.chatHistory;
    }

    public static int limit() {
        return Math.max(100, UtilisConfig.INSTANCE.chatHistoryLimit);
    }

    public static boolean isRestoring() {
        return restoring;
    }

    /** Changes whenever a message is added; lets the search know when to refresh. */
    public static int version() {
        return version;
    }

    public static synchronized List<Entry> entries() {
        ensureLoaded();
        return Collections.unmodifiableList(ENTRIES);
    }

    // ------------------------------------------------------------------ recording

    public static synchronized void record(ITextComponent component) {
        if (restoring || component == null || !enabled()) {
            return;
        }
        ensureLoaded();
        Entry e = new Entry(System.currentTimeMillis(), component.createCopy());
        ENTRIES.add(e);
        version++;
        int limit = limit();
        boolean trimmed = false;
        while (ENTRIES.size() > limit) {
            ENTRIES.remove(0);
            trimmed = true;
        }
        append(e);
        if (trimmed && fileLines > limit * 2) {
            rewrite();
        }
    }

    private static File file() {
        if (file == null) {
            file = new File(new File(Minecraft.getMinecraft().mcDataDir, Reference.MOD_ID), "chat_history.log");
        }
        return file;
    }

    private static String serialize(Entry e) {
        return e.time + "\t" + ITextComponent.Serializer.componentToJson(e.component);
    }

    private static void append(Entry e) {
        try {
            File f = file();
            f.getParentFile().mkdirs();
            byte[] data = (serialize(e) + "\n").getBytes(StandardCharsets.UTF_8);
            Files.write(f.toPath(), data, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            fileLines++;
        } catch (IOException | RuntimeException ex) {
            failed(ex);
        }
    }

    private static void rewrite() {
        try {
            StringBuilder sb = new StringBuilder();
            for (Entry e : ENTRIES) {
                sb.append(serialize(e)).append('\n');
            }
            File f = file();
            File tmp = new File(f.getParentFile(), f.getName() + ".tmp");
            Files.write(tmp.toPath(), sb.toString().getBytes(StandardCharsets.UTF_8));
            Files.move(tmp.toPath(), f.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            fileLines = ENTRIES.size();
        } catch (IOException | RuntimeException ex) {
            failed(ex);
        }
    }

    private static void failed(Exception ex) {
        if (!ioFailed) {
            ioFailed = true;
            UtilisLog.warn("Could not write the chat history file {}", file(), ex);
        }
    }

    private static void ensureLoaded() {
        if (loaded) {
            return;
        }
        loaded = true;
        File f = file();
        if (!f.isFile()) {
            return;
        }
        try {
            List<String> lines = Files.readAllLines(f.toPath(), StandardCharsets.UTF_8);
            fileLines = lines.size();
            for (String line : lines) {
                int tab = line.indexOf('\t');
                if (tab <= 0) {
                    continue;
                }
                try {
                    long time = Long.parseLong(line.substring(0, tab));
                    ITextComponent c = ITextComponent.Serializer.jsonToComponent(line.substring(tab + 1));
                    if (c != null) {
                        ENTRIES.add(new Entry(time, c));
                    }
                } catch (RuntimeException ignored) {
                    // damaged line: skip it
                }
            }
            int limit = limit();
            boolean trimmed = false;
            while (ENTRIES.size() > limit) {
                ENTRIES.remove(0);
                trimmed = true;
            }
            if (trimmed || ENTRIES.size() != fileLines) {
                rewrite();
            }
            UtilisLog.info("Chat history: {} messages loaded", ENTRIES.size());
        } catch (IOException | RuntimeException ex) {
            UtilisLog.warn("Could not read the chat history file {}", f, ex);
        }
    }

    // ------------------------------------------------------------------ restoring

    /** Fills a freshly emptied chat with the saved messages. */
    static synchronized void restore(GuiNewChat chat) {
        if (restored || !enabled() || !(chat instanceof ChatAccess)) {
            return;
        }
        ChatAccess access = (ChatAccess) chat;
        if (!access.utilis$isEmpty()) {
            restored = true; // vanilla kept the chat: nothing to restore
            return;
        }
        restored = true;
        ensureLoaded();
        if (ENTRIES.isEmpty()) {
            return;
        }
        restoring = true;
        try {
            for (Entry e : ENTRIES) {
                access.utilis$addRestored(e.component);
            }
            Style gray = new Style().setColor(TextFormatting.DARK_GRAY);
            access.utilis$addRestored(new TextComponentTranslation("utilis.chat.history_end").setStyle(gray));
        } finally {
            restoring = false;
        }
    }

    public static final class Events {
        @SubscribeEvent
        public void onJoin(EntityJoinWorldEvent event) {
            if (event.getWorld().isRemote && event.getEntity() instanceof EntityPlayerSP && !restored) {
                Minecraft mc = Minecraft.getMinecraft();
                if (mc.ingameGUI != null) {
                    restore(mc.ingameGUI.getChatGUI());
                }
            }
        }

        @SubscribeEvent
        public void onConnect(FMLNetworkEvent.ClientConnectedToServerEvent event) {
            restored = false;
        }

        @SubscribeEvent
        public void onDisconnect(FMLNetworkEvent.ClientDisconnectionFromServerEvent event) {
            restored = false;
        }
    }
}

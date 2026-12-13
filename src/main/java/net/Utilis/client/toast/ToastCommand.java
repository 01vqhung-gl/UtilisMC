package net.Utilis.client.toast;

import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.server.MinecraftServer;

/** Client command {@code /utilistoast [title | subtitle]}: shows a toast, to try the toast settings. */
public final class ToastCommand extends CommandBase {

    @Override
    public String getName() {
        return "utilistoast";
    }

    @Override
    public String getUsage(ICommandSender sender) {
        return "/utilistoast [title | subtitle]";
    }

    @Override
    public int getRequiredPermissionLevel() {
        return 0;
    }

    @Override
    public boolean checkPermission(MinecraftServer server, ICommandSender sender) {
        return true;
    }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args) {
        String text = String.join(" ", args).trim();
        if (text.isEmpty()) {
            UtilisToast.show("Utilis toast", "A toast resizes to its content and wraps long text onto several lines "
                    + "instead of cutting it off at the edge.");
            return;
        }
        int bar = text.indexOf('|');
        if (bar < 0) {
            UtilisToast.show(text, null);
        } else {
            UtilisToast.show(text.substring(0, bar).trim(), text.substring(bar + 1).trim());
        }
    }
}

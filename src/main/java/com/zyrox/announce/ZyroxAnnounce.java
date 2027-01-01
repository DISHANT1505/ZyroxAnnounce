package com.zyrox.announce;

import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.input.SingleOptionDialogInput;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.title.Title;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public final class ZyroxAnnounce extends JavaPlugin {

    private static final String PERMISSION = "zyroxannounce.admin";
    private int next;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        startTimer();
    }

    private void startTimer() {
        getServer().getScheduler().cancelTasks(this);
        long ticks = Math.max(10, getConfig().getInt("interval-seconds", 300)) * 20L;
        getServer().getScheduler().runTaskTimer(this, () -> {
            List<String> list = getConfig().getStringList("auto-messages");
            if (!list.isEmpty()) {
                getServer().broadcast(text(list.get(next++ % list.size())));
            }
        }, ticks, ticks);
    }

    private Component text(String s) {
        return LegacyComponentSerializer.legacyAmpersand().deserialize(s);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission(PERMISSION)) {
            return true;
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("send")) {
            send(sender, args[1].toLowerCase());
        } else if (sender instanceof Player player) {
            mainMenu(player);
        } else {
            sender.sendMessage("Use: an send <name>");
        }
        return true;
    }

    private void mainMenu(Player p) {
        show(p, "ZyroxAnnounce", List.of(), List.of(), List.of(
                button(p, "New / Edit", v -> askName(p)),
                button(p, "Saved announcements", v -> savedMenu(p)),
                button(p, "Auto messages", v -> autoMenu(p)),
                button(p, "Reload", v -> {
                    reloadConfig();
                    startTimer();
                    p.sendMessage("Reloaded.");
                    mainMenu(p);
                })));
    }

    private void askName(Player p) {
        show(p, "Announcement ka naam", List.of(),
                List.of(DialogInput.text("name", Component.text("Name")).initial("main").build()),
                List.of(button(p, "Open", v -> {
                    String name = String.valueOf(v.getText("name")).toLowerCase();
                    if (name.matches("[a-z0-9_-]{1,32}")) {
                        editor(p, name);
                    } else {
                        p.sendMessage("Naam mein sirf letters, numbers, _ ya -");
                        askName(p);
                    }
                }), button(p, "Back", v -> mainMenu(p))));
    }

    private void savedMenu(Player p) {
        List<ActionButton> buttons = new ArrayList<>();
        ConfigurationSection saved = getConfig().getConfigurationSection("announcements");
        if (saved != null) {
            for (String name : saved.getKeys(false)) {
                buttons.add(button(p, name, v -> editor(p, name)));
            }
        }
        buttons.add(button(p, "Back", v -> mainMenu(p)));
        show(p, "Saved announcements", List.of(), List.of(), buttons);
    }

    private DialogInput colorInput(String key, String label, String selected) {
        List<SingleOptionDialogInput.OptionEntry> colors = new ArrayList<>();
        for (String c : List.of("gold", "yellow", "red", "dark_red", "green", "dark_green",
                "aqua", "blue", "light_purple", "dark_purple", "white", "gray")) {
            colors.add(SingleOptionDialogInput.OptionEntry.create(c, Component.text(c), c.equals(selected)));
        }
        return DialogInput.singleOption(key, Component.text(label), colors).build();
    }

    private void editor(Player p, String name) {
        String path = "announcements." + name + ".";
        show(p, "Announcement: " + name, List.of(),
                List.of(
                        DialogInput.text("title", Component.text("Title")).maxLength(200)
                                .initial(getConfig().getString(path + "title", "")).build(),
                        colorInput("title_color", "Title colour",
                                getConfig().getString(path + "title-color", "gold")),
                        DialogInput.bool("title_bold", Component.text("Title bold"))
                                .initial(getConfig().getBoolean(path + "title-bold", false)).build(),
                        DialogInput.text("subtitle", Component.text("Subtitle")).maxLength(200)
                                .initial(getConfig().getString(path + "subtitle", "")).build(),
                        colorInput("sub_color", "Subtitle colour",
                                getConfig().getString(path + "subtitle-color", "white")),
                        DialogInput.bool("sub_bold", Component.text("Subtitle bold"))
                                .initial(getConfig().getBoolean(path + "subtitle-bold", false)).build()),
                List.of(
                        button(p, "Save", v -> {
                            save(name, v);
                            p.sendMessage("Saved " + name);
                            editor(p, name);
                        }),
                        button(p, "Save & Send", v -> {
                            save(name, v);
                            send(p, name);
                        }),
                        button(p, "Delete", v -> {
                            getConfig().set("announcements." + name, null);
                            saveConfig();
                            savedMenu(p);
                        }),
                        button(p, "Back", v -> mainMenu(p))));
    }

    private void save(String name, DialogResponseView v) {
        String path = "announcements." + name + ".";
        getConfig().set(path + "title", v.getText("title"));
        getConfig().set(path + "title-color", v.getText("title_color"));
        getConfig().set(path + "title-bold", Boolean.TRUE.equals(v.getBoolean("title_bold")));
        getConfig().set(path + "subtitle", v.getText("subtitle"));
        getConfig().set(path + "subtitle-color", v.getText("sub_color"));
        getConfig().set(path + "subtitle-bold", Boolean.TRUE.equals(v.getBoolean("sub_bold")));
        saveConfig();
    }

    private void autoMenu(Player p) {
        List<String> list = new ArrayList<>(getConfig().getStringList("auto-messages"));
        List<DialogBody> body = new ArrayList<>();
        List<SingleOptionDialogInput.OptionEntry> remove = new ArrayList<>();
        remove.add(SingleOptionDialogInput.OptionEntry.create("0", Component.text("Kuch nahi"), true));
        for (int i = 0; i < list.size(); i++) {
            body.add(DialogBody.plainMessage(text((i + 1) + ". " + list.get(i))));
            remove.add(SingleOptionDialogInput.OptionEntry.create(
                    String.valueOf(i + 1), Component.text("Message " + (i + 1)), false));
        }
        float minutes = Math.max(1, Math.min(60, getConfig().getInt("interval-seconds", 300) / 60));
        show(p, "Auto messages", body,
                List.of(
                        DialogInput.text("add", Component.text("Naya message")).maxLength(200).build(),
                        DialogInput.singleOption("remove", Component.text("Remove"), remove).build(),
                        DialogInput.numberRange("minutes", Component.text("Time (minutes)"), 1f, 60f)
                                .step(1f).initial(minutes).build()),
                List.of(button(p, "Save", v -> {
                    int index = Integer.parseInt(v.getText("remove"));
                    if (index > 0 && index <= list.size()) {
                        list.remove(index - 1);
                    }
                    String add = v.getText("add");
                    if (add != null && !add.isBlank()) {
                        list.add(add);
                    }
                    getConfig().set("auto-messages", list);
                    Float time = v.getFloat("minutes");
                    boolean changed = time != null && time != minutes;
                    if (changed) {
                        getConfig().set("interval-seconds", Math.round(time) * 60);
                    }
                    saveConfig();
                    if (changed) {
                        startTimer();
                    }
                    autoMenu(p);
                }), button(p, "Back", v -> mainMenu(p))));
    }

    private void show(Player p, String title, List<DialogBody> body,
                      List<? extends DialogInput> inputs, List<ActionButton> buttons) {
        p.showDialog(Dialog.create(builder -> builder.empty()
                .base(DialogBase.builder(Component.text(title))
                        .body(body)
                        .inputs(inputs)
                        .build())
                .type(DialogType.multiAction(buttons)
                        .exitAction(ActionButton.builder(Component.text("Close")).build())
                        .build())));
    }

    private ActionButton button(Player p, String label, Consumer<DialogResponseView> run) {
        return ActionButton.builder(Component.text(label))
                .action(DialogAction.customClick(
                        (view, audience) -> getServer().getScheduler().runTask(this, () -> {
                            if (p.isOnline() && p.hasPermission(PERMISSION)) {
                                run.accept(view);
                            }
                        }), ClickCallback.Options.builder().build()))
                .build();
    }

    private Component line(String path, String key, String defaultColor) {
        NamedTextColor color = NamedTextColor.NAMES.value(
                getConfig().getString(path + key + "-color", defaultColor));
        Component line = text(getConfig().getString(path + key, "")).colorIfAbsent(color);
        return getConfig().getBoolean(path + key + "-bold", false)
                ? line.decorate(TextDecoration.BOLD) : line;
    }

    private void send(CommandSender sender, String name) {
        String path = "announcements." + name + ".";
        if (!getConfig().contains("announcements." + name)) {
            sender.sendMessage("Yeh announcement saved nahi hai.");
            return;
        }
        Component title = line(path, "title", "gold");
        Component subtitle = line(path, "subtitle", "white");
        for (Player player : getServer().getOnlinePlayers()) {
            player.showTitle(Title.title(title, subtitle));
            player.sendMessage(title);
            player.sendMessage(subtitle);
        }
    }
}

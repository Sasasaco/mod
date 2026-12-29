package dev.sasako.modhelper;

import net.minecraft.client.Minecraft;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Список кнопок колеса: стандартные и свои, в выбранном порядке */
public final class Wheel {
    private static final String[] IDS = {"pin", "vanish", "kick", "tempmute", "tempwarn", "ban", "fly", "guide"};
    private static final String[] LABELS = {"Закреп", "Ваниш", "Кик", "Мут", "Варн", "Бан", "Флай", "Гайд"};

    record Entry(String id, String label, Runnable run) {}

    static List<Entry> all(ModHelper mod, Config config, String nick) {
        List<Entry> list = new ArrayList<>();
        for (int i = 0; i < IDS.length; i++) {
            String id = IDS[i];
            list.add(new Entry(id, LABELS[i], () -> mod.action(id).run()));
        }
        for (Config.Custom c : config.custom) {
            list.add(new Entry(c.id(), c.name(), () -> run(mod, c, nick)));
        }
        list.sort(Comparator.comparingInt(e -> {
            int at = config.order.indexOf(e.id());
            return at < 0 ? Integer.MAX_VALUE : at;
        }));
        return list;
    }

    static List<Entry> chat(ModHelper mod, Config config) {
        List<Entry> list = new ArrayList<>(all(mod, config, null));
        list.add(new Entry("hints", "Подск", () -> mod.action("hints").run()));
        list.sort(Comparator.comparingInt(e -> {
            int at = config.chatOrder.indexOf(e.id());
            return at < 0 ? Integer.MAX_VALUE : at;
        }));
        return list;
    }

    private static void run(ModHelper mod, Config.Custom c, String nick) {
        String text = Extras.fill(c.command());
        boolean needsNick = text.contains("{nick}");
        if (!c.sendNow() || (needsNick && nick == null)) {
            mod.open(text);
            return;
        }
        if (needsNick) text = text.replace("{nick}", nick);
        if (text.startsWith("/")) {
            mod.send(text);
        } else {
            Minecraft.getInstance().player.connection.sendChat(text);
        }
    }
}

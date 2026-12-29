package dev.sasako.modhelper;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Кнопки над чатом в выбранном порядке */
final class ChatRow {
    static List<Wheel.Entry> all(ModHelper mod, Config config) {
        List<Wheel.Entry> list = Wheel.all(mod, config, null);
        list.add(new Wheel.Entry("hints", "Подск", () -> mod.action("hints").run()));
        list.sort(Comparator.comparingInt(e -> {
            int at = config.chatOrder.indexOf(e.id());
            return at < 0 ? Integer.MAX_VALUE : at;
        }));
        return list;
    }

    static List<Wheel.Entry> visible(ModHelper mod, Config config) {
        List<Wheel.Entry> list = new ArrayList<>(all(mod, config));
        list.removeIf(e -> config.chatHidden.contains(e.id()));
        return list;
    }
}

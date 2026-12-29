package dev.sasako.modhelper;

import net.minecraft.client.Minecraft;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Подстановки, личные сообщения и коды чибиков */
final class Extras {
    static String lastPm;
    static Config.Buddy offered;

    private static final String NICK = "([A-Za-z0-9_]{3,16})";
    private static final Pattern CODE = Pattern.compile(
            "MHC1:([A-Za-z0-9_]{0,16});(\\d);(\\d);(\\d);(\\d);([0-9a-f]{96}|-)");

    /** {me}, {time}, {date} заменяются всегда, {nick} отдельно */
    static String fill(String text) {
        return text.replace("{me}", Minecraft.getInstance().getUser().getName())
                .replace("{time}", LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")))
                .replace("{date}", LocalDate.now().format(DateTimeFormatter.ofPattern("dd.MM.yyyy")));
    }

    /** Ник отправителя личного сообщения или null */
    static String privateSender(Config config, String message) {
        for (String format : config.pmFormats) {
            try {
                Matcher m = Pattern.compile(format.replace("{nick}", NICK)).matcher(message);
                if (m.find()) return m.group(1);
            } catch (Exception e) {
                // ошибка в своём шаблоне: пропускаем его
            }
        }
        return null;
    }

    static String code(Config.Buddy b) {
        String nick = b.nick.isBlank() ? Minecraft.getInstance().getUser().getName() : b.nick;
        return "MHC1:" + nick + ";" + b.hat + ";" + b.shirt + ";" + b.scarf + ";" + b.character + ";"
                + (b.paint.length() == 96 ? b.paint : "-");
    }

    static Config.Buddy parse(String text) {
        Matcher m = CODE.matcher(text);
        if (!m.find()) return null;
        Config.Buddy b = new Config.Buddy();
        b.nick = m.group(1);
        b.hat = Integer.parseInt(m.group(2));
        b.shirt = Integer.parseInt(m.group(3));
        b.scarf = Integer.parseInt(m.group(4));
        b.character = Integer.parseInt(m.group(5));
        b.paint = m.group(6).equals("-") ? "" : m.group(6);
        return b;
    }
}

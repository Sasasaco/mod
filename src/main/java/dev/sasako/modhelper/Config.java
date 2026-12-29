package dev.sasako.modhelper;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/** Настройки лежат в config/modhelper.json */
public class Config {
    public String remind1 = "!Напомню. На ффа, если игрок не хочет начинать пвп, то не преследуйте его! Это считается за таргет. Также нельзя мешать процессу пвп - не лезьте на прицел игроков, ходя между ними.";
    public String remind2 = "!Также запрещена задержка дуэлей как в самом режиме, так и на аренах ФФА. (правило 2.5)";
    public String ban = "/tempban {nick} 2h 2.5";
    public String guide = "https://sites.google.com/view/personalcristalium?usp=sharing";
    public boolean soundOn = true;
    public int soundVolume = 30;
    public int soundType = 0;
    public int wheelColor = 0;
    public int wheelRadius = 90;
    public boolean hoverTimer = false;
    public int hoverMs = 700;
    public java.util.Set<String> hidden = new java.util.HashSet<>();
    public boolean chibi = true;
    public int chibiSize = 2;
    public int chibiHat = 1;
    public int buttonSize = 21;
    public boolean showHints = true;
    public java.util.List<String> order = new java.util.ArrayList<>();
    public java.util.List<Custom> custom = new java.util.ArrayList<>();

    public record Custom(String id, String name, String command, boolean sendNow) {}

    public boolean popups = true;
    public int popupColor = 0;
    public boolean popupLeft = false;
    public int popupSeconds = 4;
    public boolean joinAlert = true;
    public java.util.List<String> badNicks = new java.util.ArrayList<>(java.util.List.of("1488", "svo"));
    public boolean hidePunish = false;
    public java.util.List<Extra> extra = new java.util.ArrayList<>();
    public String friendNick = "";

    public record Extra(String word, String title) {}

    public java.util.List<String> chatOrder = new java.util.ArrayList<>();
    public java.util.Set<String> chatHidden = new java.util.HashSet<>();
    public int popupWidth = 200;


    public double popupFx = 1.0;
    public double popupFy = 0.0;
    public boolean alertSpec = true;
    public boolean alertWords = true;
    public boolean alertExtra = true;
    public Buddy me = new Buddy();
    public java.util.List<Buddy> buddies = new java.util.ArrayList<>();

    /** Наряд и характер чибика; пустой ник = ты сам */
    public static class Buddy {
        public String nick = "";
        public int hat = 0;
        public int shirt = 0;
        public int scarf = 0;
        public int character = 0;
        public String paint = "";
    }

    public boolean chibiNames = true;
    public boolean realMove = false;
    /** Как выглядит личное сообщение на сервере; {nick} = отправитель (это регулярные выражения) */
    public java.util.List<String> pmFormats = new java.util.ArrayList<>(java.util.List.of(
            "{nick} ?(?:->|→|») ?(?:я|Я|вам|Вам|me|Me)\\b",
            "(?:ЛС|PM|MSG)\\]? ?(?:от )?{nick}",
            "{nick} (?:whispers to you|шепчет вам)",
            "^От {nick}"));

    public record MenuAction(String label, String command, boolean sendNow) {}
    public java.util.List<MenuAction> playerMenu;

    /** Меню по правой кнопке; в первый раз собирается из прежних команд */
    java.util.List<MenuAction> menu() {
        if (playerMenu == null) {
            playerMenu = new java.util.ArrayList<>();
            playerMenu.add(new MenuAction("Ответить", "/msg {nick} ", false));
            playerMenu.add(new MenuAction("Телепорт", tp, true));
            playerMenu.add(new MenuAction("Варн 2h 2.5", tempwarn, false));
            playerMenu.add(new MenuAction("Бан 2h 2.5", ban, false));
            playerMenu.add(new MenuAction("Кик за ник", kick, false));
            playerMenu.add(new MenuAction("Мут", tempmute, false));
            for (Reason r : muteReasons) {
                playerMenu.add(new MenuAction("Мут: " + r.label(), tempmute + r.args(), false));
            }
        }
        return playerMenu;
    }

    public int pinDelaySeconds = 3;
    public String vanish = "vanish";
    public String kick = "/kick {nick} Смените ник !!!";
    public String tempmute = "/tempmute {nick} ";
    public String tempwarn = "/tempwarn {nick} 2h 2.5";

    public String fly = "fly";
    public String tp = "/tp {nick}";

    /** Кнопки мута в меню: название и то, что дописать после ника. Замени на сроки и пункты своего сервера */
    public List<Reason> muteReasons = List.of(
            new Reason("Оскорбления", "30m оскорбления"),
            new Reason("Флуд", "15m флуд"),
            new Reason("Реклама", "1d реклама"));

    public record Reason(String label, String args) {}

    /** Звёздочка в конце = любые окончания (таргет* поймает «таргетит») */
    public List<String> words = List.of(
            "сасасако*", "сасако*", "сасок", "сасун*", "sasasaco", "sasaco", "sasako",
            "хелпер*", "модер*", "таргет*", "задежк*", "задерж*", "тп");

    void save() {
        try {
            Files.writeString(FabricLoader.getInstance().getConfigDir().resolve("modhelper.json"),
                    new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(this),
                    StandardCharsets.UTF_8);
        } catch (Exception e) {
            System.err.println("[ModHelper] Не удалось сохранить настройки: " + e);
        }
    }

    static Config load() {
        Path path = FabricLoader.getInstance().getConfigDir().resolve("modhelper.json");
        Gson gson = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
        try {
            if (Files.exists(path)) {
                Config c = gson.fromJson(Files.readString(path, StandardCharsets.UTF_8), Config.class);
                if (c != null) {
                    // старый шаблон из прошлых версий был без срока
                    if ("/tempwarn {nick} 2.5".equals(c.tempwarn)) c.tempwarn = "/tempwarn {nick} 2h 2.5";
                    if (!c.friendNick.isBlank()) { // переносим друга из прошлой версии
                        Buddy friend = new Buddy();
                        friend.nick = c.friendNick;
                        c.buddies.add(friend);
                        c.friendNick = "";
                    }
                    return c;
                }
            } else {
                Files.writeString(path, gson.toJson(new Config()), StandardCharsets.UTF_8);
            }
        } catch (Exception e) {
            System.err.println("[ModHelper] Ошибка в modhelper.json, беру стандартные настройки: " + e);
        }
        return new Config();
    }
}

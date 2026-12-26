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
    public String vanish = "vanish";
    public String kick = "/kick {nick} Смените ник !!!";
    public String tempmute = "/tempmute {nick} ";
    public String tempwarn = "/tempwarn {nick} 2.5";

    /** Звёздочка в конце = любые окончания (таргет* поймает «таргетит») */
    public List<String> words = List.of(
            "сасасако*", "сасако*", "сасок", "сасун*", "sasasaco", "sasaco", "sasako",
            "хелпер*", "модер*", "таргет*", "задежк*", "задерж*", "тп");

    static Config load() {
        Path path = FabricLoader.getInstance().getConfigDir().resolve("modhelper.json");
        Gson gson = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
        try {
            if (Files.exists(path)) {
                Config c = gson.fromJson(Files.readString(path, StandardCharsets.UTF_8), Config.class);
                if (c != null) return c;
            } else {
                Files.writeString(path, gson.toJson(new Config()), StandardCharsets.UTF_8);
            }
        } catch (Exception e) {
            System.err.println("[ModHelper] Ошибка в modhelper.json, беру стандартные настройки: " + e);
        }
        return new Config();
    }
}

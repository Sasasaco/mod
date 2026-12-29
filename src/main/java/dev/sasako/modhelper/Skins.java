package dev.sasako.modhelper;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.Base64;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/** Скины по нику: свой файл, потом Mojang (лицензия), потом Ely.by */
public final class Skins {
    record Look(Identifier texture, boolean slim, boolean local) {}
    private record Png(byte[] data, Boolean slim, boolean local) {}
    private static final class Entry { volatile Look look; }

    private static final Map<String, Entry> CACHE = new ConcurrentHashMap<>();
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NORMAL).connectTimeout(Duration.ofSeconds(8)).build();

    private static Path file(String key) {
        return FabricLoader.getInstance().getConfigDir().resolve("modhelper").resolve("skins").resolve(key + ".png");
    }

    private static boolean valid(String nick) {
        return nick.matches("[A-Za-z0-9_]{1,16}");
    }

    /** null = ещё грузится или скин не нашёлся */
    static Look get(String nick) {
        if (!valid(nick)) return null;
        String key = nick.toLowerCase();
        Entry entry = CACHE.get(key);
        if (entry == null) {
            Entry fresh = new Entry();
            CACHE.put(key, fresh);
            CompletableFuture.supplyAsync(() -> fetch(nick, key)).thenAccept(png -> {
                if (png != null) Minecraft.getInstance().execute(() -> fresh.look = register(key, png));
            });
            entry = fresh;
        }
        return entry.look;
    }

    static void refresh(String nick) {
        CACHE.remove(nick.toLowerCase());
    }

    static boolean importFile(String nick, Path source) {
        if (!valid(nick) || !source.toString().toLowerCase().endsWith(".png")) return false;
        try (NativeImage image = NativeImage.read(new ByteArrayInputStream(Files.readAllBytes(source)))) {
            if (image.getWidth() != 64 || (image.getHeight() != 64 && image.getHeight() != 32)) return false;
            Path target = file(nick.toLowerCase());
            Files.createDirectories(target.getParent());
            Files.copy(source, target, StandardCopyOption.REPLACE_EXISTING);
            refresh(nick);
            return true;
        } catch (Exception e) {
            System.err.println("[ModHelper] Не удалось взять скин: " + e);
            return false;
        }
    }

    private static byte[] download(String url) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(10)).build();
        HttpResponse<byte[]> response = HTTP.send(request, HttpResponse.BodyHandlers.ofByteArray());
        return response.statusCode() == 200 && response.body().length < 1_000_000 ? response.body() : null;
    }

    private static JsonObject json(byte[] data) {
        return JsonParser.parseString(new String(data, StandardCharsets.UTF_8)).getAsJsonObject();
    }

    private static Png fetch(String nick, String key) {
        try {
            if (Files.exists(file(key))) return new Png(Files.readAllBytes(file(key)), null, true);
        } catch (Exception e) {
            System.err.println("[ModHelper] Файл скина не читается: " + e);
        }
        try {
            byte[] id = download("https://api.mojang.com/users/profiles/minecraft/" + nick);
            if (id != null) {
                byte[] profile = download("https://sessionserver.mojang.com/session/minecraft/profile/"
                        + json(id).get("id").getAsString());
                if (profile != null) {
                    String value = json(profile).getAsJsonArray("properties").get(0).getAsJsonObject()
                            .get("value").getAsString();
                    JsonObject skin = json(Base64.getDecoder().decode(value))
                            .getAsJsonObject("textures").getAsJsonObject("SKIN");
                    if (skin != null) {
                        byte[] png = download(skin.get("url").getAsString().replace("http://", "https://"));
                        if (png != null) return new Png(png, skin.has("metadata"), false);
                    }
                }
            }
        } catch (Exception e) {
            System.err.println("[ModHelper] Mojang не отдал скин " + nick + ": " + e);
        }
        try {
            byte[] png = download("https://skinsystem.ely.by/skins/" + nick + ".png");
            if (png != null) return new Png(png, null, false);
        } catch (Exception e) {
            System.err.println("[ModHelper] Ely.by не отдал скин " + nick + ": " + e);
        }
        return null;
    }

    private static Look register(String key, Png png) {
        try {
            NativeImage image = NativeImage.read(new ByteArrayInputStream(png.data()));
            if (image.getWidth() != 64 || (image.getHeight() != 64 && image.getHeight() != 32)) {
                image.close();
                return null;
            }
            if (image.getHeight() == 32) image = upgrade(image);
            boolean slim = png.slim() != null ? png.slim() : (image.getPixel(54, 20) >>> 24) == 0;
            Identifier id = Identifier.fromNamespaceAndPath("modhelper", "skins/" + key);
            Minecraft.getInstance().getTextureManager()
                    .register(id, new DynamicTexture(() -> "modhelper skin " + key, image));
            return new Look(id, slim, png.local());
        } catch (Exception e) {
            System.err.println("[ModHelper] Скин повреждён: " + e);
            return null;
        }
    }

    /** Старые скины 64x32: левые рука и нога берутся с правых */
    private static NativeImage upgrade(NativeImage old) {
        NativeImage full = new NativeImage(64, 64, true);
        for (int x = 0; x < 64; x++) {
            for (int y = 0; y < 32; y++) full.setPixel(x, y, old.getPixel(x, y));
        }
        for (int x = 0; x < 16; x++) {
            for (int y = 0; y < 16; y++) {
                full.setPixel(16 + x, 48 + y, old.getPixel(x, 16 + y));
                full.setPixel(32 + x, 48 + y, old.getPixel(40 + x, 16 + y));
            }
        }
        old.close();
        return full;
    }
}

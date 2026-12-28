package dev.sasako.modhelper;

import net.fabricmc.loader.api.FabricLoader;

import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.FloatControl;
import javax.sound.sampled.LineEvent;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Свой звук: config/modhelper/sound.wav */
public final class CustomSound {
    static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("modhelper").resolve("sound.wav");
    }

    static boolean importFile(Path source) {
        if (!source.toString().toLowerCase().endsWith(".wav")) return false;
        try (AudioInputStream check = AudioSystem.getAudioInputStream(source.toFile())) {
            Files.createDirectories(file().getParent());
            Files.copy(source, file(), StandardCopyOption.REPLACE_EXISTING);
            return true;
        } catch (Exception e) {
            System.err.println("[ModHelper] Не удалось взять звук: " + e);
            return false;
        }
    }

    /** false = файла нет или он не читается */
    static boolean play(int volumePercent) {
        if (!Files.exists(file())) return false;
        try (AudioInputStream in = AudioSystem.getAudioInputStream(file().toFile())) {
            Clip clip = AudioSystem.getClip();
            clip.open(in);
            if (clip.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
                FloatControl gain = (FloatControl) clip.getControl(FloatControl.Type.MASTER_GAIN);
                float db = (float) (20 * Math.log10(volumePercent / 100.0));
                gain.setValue(Math.max(gain.getMinimum(), Math.min(gain.getMaximum(), db)));
            }
            clip.addLineListener(event -> {
                if (event.getType() == LineEvent.Type.STOP) clip.close();
            });
            clip.start();
            return true;
        } catch (Exception e) {
            System.err.println("[ModHelper] Не удалось проиграть звук: " + e);
            return false;
        }
    }
}

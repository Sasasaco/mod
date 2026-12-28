package dev.sasako.modhelper;

import javazoom.jl.decoder.Bitstream;
import javazoom.jl.decoder.Decoder;
import javazoom.jl.decoder.Header;
import javazoom.jl.decoder.SampleBuffer;
import net.fabricmc.loader.api.FabricLoader;

import javax.sound.sampled.AudioFileFormat;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.FloatControl;
import javax.sound.sampled.LineEvent;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Свой звук: config/modhelper/sound.wav */
public final class CustomSound {
    static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("modhelper").resolve("sound.wav");
    }

    static boolean importFile(Path source) {
        if (source.toString().toLowerCase().endsWith(".mp3")) return convert(source);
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

    /** mp3 → wav, берём не больше 10 секунд */
    private static boolean convert(Path source) {
        try (InputStream in = Files.newInputStream(source)) {
            Bitstream stream = new Bitstream(in);
            Decoder decoder = new Decoder();
            ByteArrayOutputStream pcm = new ByteArrayOutputStream();
            int rate = 0, channels = 0;
            Header header;
            while ((header = stream.readFrame()) != null) {
                SampleBuffer buffer = (SampleBuffer) decoder.decodeFrame(header, stream);
                rate = buffer.getSampleFrequency();
                channels = buffer.getChannelCount();
                short[] data = buffer.getBuffer();
                for (int i = 0; i < buffer.getBufferLength(); i++) {
                    pcm.write(data[i] & 255);
                    pcm.write((data[i] >> 8) & 255);
                }
                stream.closeFrame();
                if (pcm.size() > rate * channels * 2 * 10) break;
            }
            if (rate == 0) return false;
            byte[] bytes = pcm.toByteArray();
            AudioFormat format = new AudioFormat(rate, 16, channels, true, false);
            Files.createDirectories(file().getParent());
            AudioSystem.write(new AudioInputStream(new ByteArrayInputStream(bytes), format,
                    bytes.length / format.getFrameSize()), AudioFileFormat.Type.WAVE, file().toFile());
            return true;
        } catch (Exception e) {
            System.err.println("[ModHelper] Не удалось конвертировать mp3: " + e);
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

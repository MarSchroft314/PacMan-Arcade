import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.ArrayBlockingQueue;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.SourceDataLine;

/**
 * Pure-JDK retro arcade sound synthesizer. Pre-renders short 16-bit PCM wave
 * buffers and drains playback requests on one daemon thread so the Swing EDT
 * never blocks. Headless or audio-less systems degrade silently.
 */
final class ArcadeSound {
    private static final float SAMPLE_RATE = 22050f;
    private static final double AMPLITUDE = 0.16;
    private static final AudioFormat FORMAT = new AudioFormat(SAMPLE_RATE, 16, 1, true, false);

    private final ArrayBlockingQueue<ArcadeModel.Sound> queue = new ArrayBlockingQueue<>(8);
    private final Map<ArcadeModel.Sound, byte[]> clips = new EnumMap<>(ArcadeModel.Sound.class);
    private final byte[] chompAlt;
    private final Thread worker;
    private volatile boolean muted;
    private volatile boolean closed;
    private volatile SourceDataLine line;
    private boolean chompPhase;

    ArcadeSound() {
        clips.put(ArcadeModel.Sound.CHOMP, toneSweep(290, 470, 0.068, true));
        chompAlt = toneSweep(470, 290, 0.068, true);
        clips.put(ArcadeModel.Sound.POWER, arpeggio(new double[] {330, 440, 554.37, 659.25}, 0.055, false));
        clips.put(ArcadeModel.Sound.GHOST, toneSweep(320, 1020, 0.16, false));
        clips.put(ArcadeModel.Sound.FRUIT, arpeggio(new double[] {659.25, 880, 1174.66}, 0.055, true));
        clips.put(ArcadeModel.Sound.FRUIT_SPAWN, arpeggio(new double[] {880, 1046.5}, 0.05, true));
        clips.put(ArcadeModel.Sound.DEATH, deathWarble());
        clips.put(ArcadeModel.Sound.CLEAR, arpeggio(new double[] {523.25, 659.25, 783.99, 1046.50}, 0.085, false));

        worker = new Thread(this::runLoop, "ArcadeSound");
        worker.setDaemon(true);
        worker.start();
    }

    boolean isMuted() {
        return muted;
    }

    void setMuted(boolean muted) {
        this.muted = muted;
        if (muted) {
            queue.clear();
            SourceDataLine active = line;
            if (active != null) {
                try {
                    active.flush();
                } catch (Throwable ignored) {
                    // Ignore audio device teardown glitches.
                }
            }
        }
    }

    void play(ArcadeModel.Sound sound) {
        if (sound == null || muted || closed) return;
        queue.offer(sound);
    }

    void close() {
        closed = true;
        queue.clear();
        worker.interrupt();
        SourceDataLine active = line;
        line = null;
        if (active != null) {
            try {
                active.stop();
                active.flush();
                active.close();
            } catch (Throwable ignored) {
                // Ignore audio close errors on exit.
            }
        }
    }

    private void runLoop() {
        try {
            DataLine.Info info = new DataLine.Info(SourceDataLine.class, FORMAT);
            if (!AudioSystem.isLineSupported(info)) return;
            SourceDataLine opened = (SourceDataLine) AudioSystem.getLine(info);
            opened.open(FORMAT, 4096);
            opened.start();
            line = opened;
            while (!closed) {
                ArcadeModel.Sound sound = queue.take();
                if (muted || closed) continue;
                byte[] pcm;
                if (sound == ArcadeModel.Sound.CHOMP) {
                    chompPhase = !chompPhase;
                    pcm = chompPhase ? clips.get(ArcadeModel.Sound.CHOMP) : chompAlt;
                } else {
                    pcm = clips.get(sound);
                }
                if (pcm != null) {
                    opened.write(pcm, 0, pcm.length);
                }
            }
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        } catch (Throwable ignored) {
            // Systems without an available audio mixer continue silently.
        } finally {
            SourceDataLine active = line;
            line = null;
            if (active != null) {
                try {
                    active.stop();
                    active.close();
                } catch (Throwable ignored) {
                    // Ignore shutdown failures.
                }
            }
        }
    }

    private static byte[] toneSweep(double startHz, double endHz, double durationSec, boolean triangle) {
        int samples = Math.max(1, (int) Math.round(SAMPLE_RATE * durationSec));
        byte[] pcm = new byte[samples * 2];
        double phase = 0.0;
        for (int i = 0; i < samples; i++) {
            double progress = i / (double) samples;
            double freq = startHz + (endHz - startHz) * progress;
            phase += 2.0 * Math.PI * freq / SAMPLE_RATE;
            double wave = triangle ? (2.0 / Math.PI) * Math.asin(Math.sin(phase)) : softSquare(phase);
            double env = envelope(i, samples, 0.006);
            writeSample(pcm, i, wave * env * AMPLITUDE);
        }
        return pcm;
    }

    private static byte[] arpeggio(double[] notes, double noteSec, boolean sine) {
        int noteSamples = Math.max(1, (int) Math.round(SAMPLE_RATE * noteSec));
        byte[] pcm = new byte[notes.length * noteSamples * 2];
        double phase = 0.0;
        for (int n = 0; n < notes.length; n++) {
            double freq = notes[n];
            for (int i = 0; i < noteSamples; i++) {
                phase += 2.0 * Math.PI * freq / SAMPLE_RATE;
                double wave = sine ? Math.sin(phase) : softSquare(phase);
                double env = envelope(i, noteSamples, 0.005);
                writeSample(pcm, n * noteSamples + i, wave * env * AMPLITUDE);
            }
        }
        return pcm;
    }

    private static byte[] deathWarble() {
        int samples = (int) Math.round(SAMPLE_RATE * 0.42);
        byte[] pcm = new byte[samples * 2];
        double phase = 0.0;
        for (int i = 0; i < samples; i++) {
            double progress = i / (double) samples;
            double freq = 580.0 - 440.0 * progress + 36.0 * Math.sin(progress * 10.0 * Math.PI);
            phase += 2.0 * Math.PI * freq / SAMPLE_RATE;
            double wave = softSquare(phase);
            double env = envelope(i, samples, 0.01);
            writeSample(pcm, i, wave * env * AMPLITUDE);
        }
        return pcm;
    }

    private static double softSquare(double phase) {
        double s = Math.sin(phase);
        return Math.tanh(2.2 * s);
    }

    private static double envelope(int index, int total, double fadeSec) {
        int fade = Math.max(1, Math.min(total / 3, (int) Math.round(SAMPLE_RATE * fadeSec)));
        if (index < fade) return index / (double) fade;
        if (index >= total - fade) return (total - 1 - index) / (double) fade;
        return 1.0;
    }

    private static void writeSample(byte[] pcm, int sampleIndex, double normalized) {
        short val = (short) Math.max(Short.MIN_VALUE, Math.min(Short.MAX_VALUE, Math.round(normalized * Short.MAX_VALUE)));
        pcm[sampleIndex * 2] = (byte) (val & 0xFF);
        pcm[sampleIndex * 2 + 1] = (byte) ((val >>> 8) & 0xFF);
    }
}

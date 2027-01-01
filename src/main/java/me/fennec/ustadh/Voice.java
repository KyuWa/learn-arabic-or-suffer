package me.fennec.ustadh;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.Mixer;
import javax.sound.sampled.TargetDataLine;

/** Records the microphone while the key is held and lets the helper on this computer turn it into text. */
final class Voice {
    static final int PORT = Integer.getInteger("ustadh.voice.port", 17655);
    private static final AudioFormat FORMAT = new AudioFormat(16000, 16, 1, true, false);
    private static final int MAX_BYTES = 16000 * 2 * 10;
    private static final HttpClient HTTP = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).connectTimeout(Duration.ofSeconds(1)).build();
    private static volatile String status = "not running";
    private static volatile boolean ready, asking;
    private static long nextCheck;
    private static Recording current;
    static volatile float level;

    static boolean ready() { return ready; }
    /** The helper is a separate program, not part of this mod: players get it here and start it themselves. */
    static final String SITE = "https://learn-arabic-or-suffer.pages.dev/";
    static String status() { return status; }

    private static HttpRequest.Builder request(String path) { return HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + PORT + path)); }

    /** Looks for the helper now and then, without ever holding up the game. */
    static void tick() {
        long now = System.currentTimeMillis();
        if (!Config.get.askSpeaking || asking || now < nextCheck) return;
        asking = true;
        HTTP.sendAsync(request("/status").timeout(Duration.ofSeconds(2)).build(), HttpResponse.BodyHandlers.ofString()).whenComplete((r, e) -> {
            boolean was = ready;
            try {
                JsonObject o = e == null && r.statusCode() == 200 ? JsonParser.parseString(r.body()).getAsJsonObject() : null;
                ready = o != null && "ustadh".equals(o.get("helper").getAsString()) && o.get("ready").getAsBoolean();
                status = o == null ? "not running" : o.get("message").getAsString();
            } catch (RuntimeException bad) { ready = false; status = "not running"; }
            if (ready && !was) Ustadh.chat("Voice answers are ready. Hold " + Ustadh.talk.getTranslatedKeyMessage().getString() + " to answer spoken questions.");
            nextCheck = System.currentTimeMillis() + (ready ? 15_000 : 4_000);
            asking = false;
        });
    }

    static List<String> microphones() {
        List<String> names = new ArrayList<>();
        for (Mixer.Info i : AudioSystem.getMixerInfo())
            try { if (AudioSystem.getMixer(i).isLineSupported(new DataLine.Info(TargetDataLine.class, FORMAT))) names.add(i.getName()); } catch (RuntimeException ignored) { }
        return names;
    }

    private static final class Recording extends Thread {
        final ByteArrayOutputStream data = new ByteArrayOutputStream();
        final CompletableFuture<byte[]> done = new CompletableFuture<>();
        volatile boolean stop;
        Recording() { super("Arabic microphone"); setDaemon(true); }

        private TargetDataLine line() throws Exception {
            for (Mixer.Info i : AudioSystem.getMixerInfo()) if (i.getName().equals(Config.get.microphone))
                try { return (TargetDataLine) AudioSystem.getMixer(i).getLine(new DataLine.Info(TargetDataLine.class, FORMAT)); } catch (Exception ignored) { }
            return AudioSystem.getTargetDataLine(FORMAT);
        }
        @Override public void run() {
            try (TargetDataLine line = line()) {
                line.open(FORMAT);
                line.start();
                byte[] b = new byte[1280];
                long last = 0;
                while (data.size() < MAX_BYTES && (last == 0 || System.currentTimeMillis() < last)) {
                    if (stop && last == 0) last = System.currentTimeMillis() + 200; // people let go a little early
                    int n = line.read(b, 0, b.length), peak = 0;
                    for (int i = 0; i + 1 < n; i += 2) peak = Math.max(peak, Math.abs((short) (b[i] & 255 | b[i + 1] << 8)));
                    level = peak / 32768f;
                    data.write(b, 0, n);
                }
                done.complete(data.toByteArray());
            } catch (Exception | LinkageError e) {
                Config.LOG.warn("Microphone problem", e);
                done.completeExceptionally(e);
            } finally { level = 0; }
        }
    }

    static boolean recording() { return current != null; }
    static void start() { if (current == null) { current = new Recording(); current.start(); } }
    static void cancel() { if (current != null) { current.stop = true; current = null; } }

    /** Ends the recording; the result is the Arabic text, or an exception with a message for the player. */
    static CompletableFuture<String> finish() {
        Recording r = current;
        current = null;
        if (r == null) return CompletableFuture.failedFuture(new IllegalStateException("Nothing was recorded"));
        r.stop = true;
        return r.done.handle((pcm, e) -> {
            if (e != null) throw new IllegalStateException("The microphone did not open");
            if (pcm.length < 16000) throw new IllegalStateException("Too short: hold the key while you speak");
            return pcm;
        }).thenCompose(Voice::recognise);
    }
    /** pcm: 16 kHz, 16 bit, one channel. */
    static CompletableFuture<String> recognise(byte[] pcm) {
        return HTTP.sendAsync(request("/listen").timeout(Duration.ofSeconds(20)).header("Content-Type", "application/octet-stream")
                .POST(HttpRequest.BodyPublishers.ofByteArray(pcm)).build(), HttpResponse.BodyHandlers.ofString()).handle((r, e) -> {
            if (e != null || r.statusCode() != 200) { ready = false; throw new IllegalStateException("The voice helper did not answer"); }
            return JsonParser.parseString(r.body()).getAsJsonObject().get("text").getAsString();
        });
    }
}

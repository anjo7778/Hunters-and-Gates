import com.huntersandgates.story.voice.LocalPiperSpeech;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

/** Optional integration check with a deliberately user-supplied local engine/model configuration. */
public final class VerifyLocalSpeech {
    public static void main(String[] args) throws Exception {
        if (args.length != 2) throw new IllegalArgumentException("Usage: VerifyLocalSpeech LOCAL_SETTINGS CACHE_DIRECTORY");
        try (var provider = LocalPiperSpeech.configured(Path.of(args[0]), Path.of(args[1])).orElseThrow()) {
            String text = "The scout is waiting beside the eastern relay. Keep the route clear until the expedition arrives.";
            var first = provider.request("huntersgates:narrator", "en-US", text).get(35, TimeUnit.SECONDS);
            if (first.wave().durationMillis() < 1000 || first.wave().bytes() < 32000)
                throw new AssertionError("Actual local speech was empty or implausibly short");
            var cached = provider.request("huntersgates:narrator", "en-US", text).get(5, TimeUnit.SECONDS);
            if (!cached.cached() || !cached.key().equals(first.key()) || cached.wave().durationMillis() != first.wave().durationMillis())
                throw new AssertionError("Identical speech did not resolve through the completed PCM cache");
            var cancelled = provider.request("huntersgates:narrator", "en-US", text + " Wait for my signal.");
            provider.cancelAll();
            if (!cancelled.isCancelled()) throw new AssertionError("Cancelled preparation remained deliverable");
            System.out.println("{\"provider\":\"local_piper\",\"actual_pcm\":true,\"cache_hit\":true,\"cancelled\":true,"
                    + "\"duration_ms\":" + first.wave().durationMillis() + ",\"sample_rate\":" + first.wave().sampleRate()
                    + ",\"cache_key\":\"" + first.key() + "\"}");
        }
    }
}

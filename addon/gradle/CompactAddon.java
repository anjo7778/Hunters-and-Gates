import com.googlecode.pngtastic.core.processing.zopfli.Options;
import com.googlecode.pngtastic.core.processing.zopfli.Zopfli;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import org.apache.commons.compress.archivers.zip.Zip64Mode;
import org.apache.commons.compress.archivers.zip.ZipArchiveEntry;
import org.apache.commons.compress.archivers.zip.ZipArchiveOutputStream;
import org.apache.commons.compress.archivers.zip.ZipFile;

/** Build-only second pass over the unsigned, deterministic Ant archive.
 * Keep order and metadata. Only replace a class stream if DEFLATE shrinks it.
 * The Gradle task compares every unpacked byte before replacing the JAR. */
final class CompactAddon {
    public static void main(String[] args) throws IOException {
        Path source = Path.of(args[0]), target = Path.of(args[1]);
        if (Files.exists(target)) throw new IOException("Expected a fresh output");
        var compressor = new Zopfli(65536);
        var options = new Options(Options.OutputFormat.DEFLATE, Options.BlockSplitting.NONE, 3);
        long saved = 0;
        int changed = 0;
        try (var input = ZipFile.builder().setPath(source).get();
             var output = new ZipArchiveOutputStream(target)) {
            output.setUseZip64(Zip64Mode.Never);
            var entries = input.getEntriesInPhysicalOrder();
            while (entries.hasMoreElements()) {
                var original = entries.nextElement();
                var entry = new ZipArchiveEntry(original);
                if (entry.getMethod() == ZipEntry.DEFLATED && entry.getName().endsWith(".class")
                        && entry.getSize() >= 512 && entry.getSize() <= 65536) {
                    var trial = new ByteArrayOutputStream();
                    try (var bytes = input.getInputStream(original)) {
                        compressor.compress(options, bytes.readAllBytes(), trial);
                    }
                    if (trial.size() < entry.getCompressedSize()) {
                        saved += entry.getCompressedSize() - trial.size();
                        changed++;
                        entry.setCompressedSize(trial.size());
                        output.addRawArchiveEntry(entry, new ByteArrayInputStream(trial.toByteArray()));
                        continue;
                    }
                }
                try (var raw = input.getRawInputStream(original)) {
                    output.addRawArchiveEntry(entry, raw);
                }
            }
        }
        System.out.println("Recompressed " + changed + " classes, saved " + saved + " stream bytes");
    }
}

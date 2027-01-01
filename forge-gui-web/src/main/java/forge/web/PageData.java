package forge.web;

import org.apache.commons.io.FileUtils;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.IntConsumer;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/** The game's data and the player's saves, as files in the browser's own storage. */
final class PageData {
    /** Written last, so data whose unpacking was cut short is unpacked again. */
    private static final String MARK = "unpacked";
    /** In every copy of the saves, so another zip is not taken for one. */
    private static final String SAVES_MARK = "myforge-saves.txt";

    private PageData() {
    }

    /** Unpacks the game's data when this build's is not there yet. */
    static void prepare(final File zip, final File home, final String version, final IntConsumer progress) throws IOException {
        final File mark = new File(home, MARK);
        if (mark.isFile() && version.equals(FileUtils.readFileToString(mark, StandardCharsets.UTF_8))) {
            return;
        }
        FileUtils.deleteQuietly(mark);
        home.mkdirs();
        try (InputStream in = new FileInputStream(zip)) {
            unpack(in, home, progress);
        }
        FileUtils.writeStringToFile(mark, version, StandardCharsets.UTF_8);
    }

    private static void unpack(final InputStream from, final File to, final IntConsumer progress) throws IOException {
        int n = 0;
        final String root = to.getCanonicalPath() + File.separator;
        try (ZipInputStream zip = new ZipInputStream(from)) {
            for (ZipEntry e = zip.getNextEntry(); e != null; e = zip.getNextEntry()) {
                final File file = new File(to, e.getName());
                if (!file.getCanonicalPath().startsWith(root)) {
                    throw new IOException("Not a path of the archive's own: " + e.getName());
                }
                if (e.isDirectory()) {
                    continue;
                }
                file.getParentFile().mkdirs();
                try (OutputStream out = new FileOutputStream(file)) {
                    zip.transferTo(out);
                }
                if (++n % 100 == 0) {
                    progress.accept(n);
                }
            }
        }
    }

    /** The player's saves as one zip. */
    static byte[] backup(final File user) throws IOException {
        final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes); Stream<Path> files = Files.walk(user.toPath())) {
            zip.putNextEntry(new ZipEntry(SAVES_MARK));
            zip.write("A copy of MyForge's saves".getBytes(StandardCharsets.UTF_8));
            for (final Path p : files.filter(Files::isRegularFile).filter(f -> !f.toString().endsWith(".log")).toList()) {
                zip.putNextEntry(new ZipEntry(user.toPath().relativize(p).toString().replace(File.separatorChar, '/')));
                zip.write(Files.readAllBytes(p));
            }
        }
        return bytes.toByteArray();
    }

    /** Puts a copy of the saves in place of the ones here. Returns false, with nothing changed, when it is not such a copy. */
    static boolean restore(final byte[] copy, final File user) throws IOException {
        final File next = new File(user.getPath() + ".new");
        FileUtils.deleteDirectory(next);
        next.mkdirs();
        try {
            unpack(new ByteArrayInputStream(copy), next, n -> { });
        } catch (final IOException | IllegalArgumentException e) {
            FileUtils.deleteDirectory(next);
            return false;
        }
        if (!new File(next, SAVES_MARK).delete()) {
            FileUtils.deleteDirectory(next);
            return false;
        }
        final File old = new File(user.getPath() + ".old");
        FileUtils.deleteDirectory(old);
        if (user.exists() && !user.renameTo(old)) {
            throw new IOException("The saves could not be moved aside");
        }
        if (!next.renameTo(user)) {
            old.renameTo(user);
            throw new IOException("The copy could not be put in place");
        }
        return true;
    }
}

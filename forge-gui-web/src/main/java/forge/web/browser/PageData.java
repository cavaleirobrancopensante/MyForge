package forge.web.browser;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** Puts the game's data in the browser's storage. */
final class PageData {
    private PageData() {
    }

    static int unpack(final InputStream from, final File to) throws IOException {
        int n = 0;
        final byte[] buffer = new byte[1 << 16];
        try (ZipInputStream zip = new ZipInputStream(from)) {
            for (ZipEntry e = zip.getNextEntry(); e != null; e = zip.getNextEntry()) {
                final File file = new File(to, e.getName());
                if (!file.getCanonicalPath().startsWith(to.getCanonicalPath())) {
                    throw new IOException(e.getName());
                }
                if (e.isDirectory()) {
                    file.mkdirs();
                    continue;
                }
                file.getParentFile().mkdirs();
                try (OutputStream out = new FileOutputStream(file)) {
                    for (int r = zip.read(buffer); r > 0; r = zip.read(buffer)) {
                        out.write(buffer, 0, r);
                    }
                }
                if (++n % 500 == 0) {
                    System.out.println("PROBE unpacked " + n);
                }
            }
        }
        return n;
    }
}

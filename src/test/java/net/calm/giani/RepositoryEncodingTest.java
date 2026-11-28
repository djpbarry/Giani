/*
 * Copyright (C) 2026 David Barry <david.barry at crick dot ac dot uk>
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package net.calm.giani;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Every text file in the repository must be UTF-8 without a byte-order mark and
 * must not contain "mojibake": UTF-8 that was read as Windows-1252 and saved
 * again, which turns each em dash or arrow into two or three unrelated accented
 * characters. That happened to {@code REVISION_LOG.md} in the 2026-11-28 merge, where it sat
 * unnoticed until a later review. Windows PowerShell 5.1's {@code Set-Content},
 * {@code Out-File} and {@code >} are the usual cause.
 * <p>
 * The patterns below are written as {@code \}{@code u} escapes so that this file
 * does not contain the sequences it forbids.
 */
class RepositoryEncodingTest {

    private static final Set<String> TEXT_EXTENSIONS = Set.of(
            "md", "rst", "java", "xml", "cff", "yml", "yaml", "cmd", "bat", "py",
            "json", "txt", "config", "properties");

    private static final Set<String> SKIPPED_DIRECTORIES = Set.of(
            ".git", "target", "test_data", "assets", "integration-surefire-reports", ".idea");

    private static final long MAX_BYTES = 5L * 1024 * 1024;

    /**
     * What a UTF-8 continuation byte (0x80-0xBF) looks like once decoded as
     * Windows-1252: the Latin-1 range itself plus the characters Windows-1252
     * puts in 0x80-0x9F.
     */
    private static final String CP1252_CONTINUATION =
            "[\u0080-¿ŒœŠšŸŽžƒˆ˜"
                    + "–—‘-‚“-„†-•…‰‹›€™]";

    /**
     * A UTF-8 lead byte for a two- or three-byte character (0xC2, 0xC3, 0xE2)
     * decoded as Windows-1252, directly followed by such a continuation.
     */
    private static final Pattern MOJIBAKE = Pattern.compile("[ÂÃâ]" + CP1252_CONTINUATION);

    private static final int SNIPPET_LENGTH = 40;

    /**
     * @return what is wrong with the content of one file, one entry per
     * problem, each naming its line where there is one; empty if it is clean
     */
    static List<String> problemsIn(byte[] bytes) {
        List<String> problems = new ArrayList<>();
        if (bytes.length >= 3 && (bytes[0] & 0xff) == 0xef && (bytes[1] & 0xff) == 0xbb && (bytes[2] & 0xff) == 0xbf) {
            problems.add("starts with a UTF-8 byte-order mark");
        }
        String text;
        try {
            text = StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes))
                    .toString();
        } catch (CharacterCodingException e) {
            problems.add("is not valid UTF-8 (" + e.getMessage() + ")");
            return problems;
        }
        String[] lines = text.split("\n", -1);
        for (int i = 0; i < lines.length; i++) {
            Matcher m = MOJIBAKE.matcher(lines[i]);
            if (m.find()) {
                int from = Math.max(0, m.start() - 10);
                int to = Math.min(lines[i].length(), from + SNIPPET_LENGTH);
                problems.add("line " + (i + 1) + " looks like UTF-8 read as Windows-1252: '"
                        + lines[i].substring(from, to).replace("\r", "") + "'");
            }
        }
        return problems;
    }

    private static byte[] utf8(String s) {
        return s.getBytes(StandardCharsets.UTF_8);
    }

    /** Re-creates the 2026-11-28 damage: UTF-8 bytes shown through Windows-1252. */
    private static byte[] garbled(String s) {
        return new String(utf8(s), java.nio.charset.Charset.forName("windows-1252")).getBytes(StandardCharsets.UTF_8);
    }

    @Test
    void detectsTextThatWasReadAsWindows1252AndSavedAgain() {
        assertFalse(problemsIn(garbled("## 2026-11-28 — Rename (3.16.0)")).isEmpty(), "em dash");
        assertFalse(problemsIn(garbled("`3.15.1` → `3.16.0`")).isEmpty(), "arrow");
        assertFalse(problemsIn(garbled("pom-scijava ≥ 45")).isEmpty(), "greater-or-equal");
        assertFalse(problemsIn(garbled("Radius (µm)")).isEmpty(), "micro sign");
        assertFalse(problemsIn(garbled("it’s")).isEmpty(), "curly apostrophe");
        assertFalse(problemsIn(garbled("Browse…")).isEmpty(), "ellipsis");
        assertFalse(problemsIn(garbled("4× faster")).isEmpty(), "multiplication sign");
        assertFalse(problemsIn(garbled("✔ fixed")).isEmpty(), "check mark");
    }

    @Test
    void namesTheLineOfTheProblem() {
        List<String> problems = problemsIn(concat(utf8("fine\nalso fine\n"), garbled("bad — line\n")));
        assertEquals(1, problems.size());
        assertTrue(problems.get(0).startsWith("line 3 "), problems.get(0));
    }

    @Test
    void acceptsLegitimateNonAsciiText() {
        assertTrue(problemsIn(utf8("## 2026-11-28 — Rename (3.16.0)\n`3.15.1` → `3.16.0`\n"
                + "Radius (µm), ≥ 45, it’s, Browse…, 4×, ✔\n"
                + "Ångström, café, naïve, Über\n")).isEmpty());
        assertTrue(problemsIn(utf8("plain ASCII\r\nwith CRLF\r\n")).isEmpty());
        assertTrue(problemsIn(new byte[0]).isEmpty());
    }

    @Test
    void detectsAByteOrderMark() {
        List<String> problems = problemsIn(concat(new byte[]{(byte) 0xef, (byte) 0xbb, (byte) 0xbf}, utf8("text\n")));
        assertEquals(1, problems.size());
        assertTrue(problems.get(0).contains("byte-order mark"));
    }

    @Test
    void detectsBytesThatAreNotUtf8() {
        // "café" saved as Windows-1252 leaves a lone 0xE9, which is not valid UTF-8.
        List<String> problems = problemsIn("café\n".getBytes(java.nio.charset.Charset.forName("windows-1252")));
        assertEquals(1, problems.size());
        assertTrue(problems.get(0).contains("not valid UTF-8"), problems.get(0));
    }

    @Test
    void everyTextFileInTheRepositoryIsCleanUtf8() throws IOException {
        Path root = Paths.get(System.getProperty("basedir", System.getProperty("user.dir"))).toAbsolutePath();
        List<String> failures = new ArrayList<>();
        int checked = 0;
        try (Stream<Path> walk = Files.walk(root)) {
            for (Path file : (Iterable<Path>) walk.filter(Files::isRegularFile)::iterator) {
                if (!isChecked(root, file)) {
                    continue;
                }
                checked++;
                for (String problem : problemsIn(Files.readAllBytes(file))) {
                    failures.add(root.relativize(file).toString().replace('\\', '/') + ": " + problem);
                }
            }
        }
        assertTrue(checked > 50, "expected to find the repository's text files under " + root + ", found " + checked);
        assertTrue(failures.isEmpty(), failures.size() + " encoding problem(s):\n" + String.join("\n", failures));
    }

    private static boolean isChecked(Path root, Path file) throws IOException {
        for (Path part : root.relativize(file)) {
            if (SKIPPED_DIRECTORIES.contains(part.toString())) {
                return false;
            }
        }
        String name = file.getFileName().toString();
        int dot = name.lastIndexOf('.');
        return dot >= 0
                && TEXT_EXTENSIONS.contains(name.substring(dot + 1).toLowerCase())
                && Files.size(file) <= MAX_BYTES;
    }

    private static byte[] concat(byte[] a, byte[] b) {
        byte[] out = new byte[a.length + b.length];
        System.arraycopy(a, 0, out, 0, a.length);
        System.arraycopy(b, 0, out, a.length, b.length);
        return out;
    }
}

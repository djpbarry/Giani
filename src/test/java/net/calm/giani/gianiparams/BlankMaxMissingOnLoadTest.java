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
package net.calm.giani.gianiparams;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.nio.file.Path;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Before 3.14.16 the Tracking panel saved {@code Max Missing Timepoints} as an
 * empty string, so every parameter file written by 3.14.0-3.14.15 (including the
 * outputs of the 3.14.13 live test) carries a blank. Loading one put the blank
 * back over the default of 2, the panel showed an empty field, and the next run
 * logged "Max frame gap not a parsable integer - using default" and saved the
 * blank again. A blank is not a value, so loading ignores it.
 */
class BlankMaxMissingOnLoadTest {

    private static File save(Path dir, String key, String value) throws Exception {
        Properties saved = new Properties();
        saved.setProperty(key, value);
        File file = dir.resolve("properties.xml").toFile();
        try (OutputStream out = new FileOutputStream(file)) {
            saved.storeToXML(out, null);
        }
        return file;
    }

    private static GianiDefaultParams load(File file) throws Exception {
        GianiDefaultParams props = new GianiDefaultParams();
        GianiDefaultParams.loadProperties(props, null, file);
        return props;
    }

    @Test
    void aBlankValueLeavesTheDefaultInPlace(@TempDir Path tmp) throws Exception {
        GianiDefaultParams props = load(save(tmp, GianiDefaultParams.TRACK_MAX_FRAME_GAP, ""));
        assertEquals("2", props.getProperty(GianiDefaultParams.TRACK_MAX_FRAME_GAP));
    }

    @Test
    void aWhitespaceOnlyValueIsBlankToo(@TempDir Path tmp) throws Exception {
        GianiDefaultParams props = load(save(tmp, GianiDefaultParams.TRACK_MAX_FRAME_GAP, "  "));
        assertEquals("2", props.getProperty(GianiDefaultParams.TRACK_MAX_FRAME_GAP));
    }

    @Test
    void aRealValueIsStillLoaded(@TempDir Path tmp) throws Exception {
        GianiDefaultParams props = load(save(tmp, GianiDefaultParams.TRACK_MAX_FRAME_GAP, "5"));
        assertEquals("5", props.getProperty(GianiDefaultParams.TRACK_MAX_FRAME_GAP));
    }

    @Test
    void aBlankUnderTheDeprecatedNameIsIgnoredToo(@TempDir Path tmp) throws Exception {
        GianiDefaultParams props = load(save(tmp, "Max Frame Gap", ""));
        assertEquals("2", props.getProperty(GianiDefaultParams.TRACK_MAX_FRAME_GAP));
        assertFalse(props.containsKey("Max Frame Gap"));
    }

    @Test
    void otherBlankValuesAreLeftAlone(@TempDir Path tmp) throws Exception {
        // Only this key is known to have been written blank by mistake; a blank
        // elsewhere may be a deliberate empty value, so it is not second-guessed.
        GianiDefaultParams props = load(save(tmp, GianiDefaultParams.TIME_SELECT, ""));
        assertEquals("", props.getProperty(GianiDefaultParams.TIME_SELECT));
    }
}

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
package net.calm.giani.macro;

import net.calm.giani.gianiparams.GianiDefaultParams;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@code Ext.run()} must have a usable output folder before the pipeline starts.
 * In the 3.19.0 live test a macro set "Output Directory" to a folder that did not
 * exist: the whole pipeline ran, then every output failed to save. The wizard and
 * the command line create their folder via {@code setOutputDirectory}; the macro
 * path did not.
 */
class GIANIMacroOutputDirectoryTest {

    private static Properties props(Path input, String output) {
        Properties props = new GianiDefaultParams();
        props.setProperty(GianiDefaultParams.INPUT_DIR_LABEL, input.toString());
        props.setProperty(GianiDefaultParams.OUTPUT_DIR_LABEL, output);
        return props;
    }

    @Test
    void missingOutputDirectoryIsCreatedWithItsParents(@TempDir Path tmp) {
        Path output = tmp.resolve("results").resolve("run1");
        Properties props = props(tmp, output.toString());

        assertTrue(GIANIMacroExecutor.prepareOutputDirectory(props));
        assertTrue(Files.isDirectory(output));
        assertEquals(output.toString(), props.getProperty(GianiDefaultParams.OUTPUT_DIR_LABEL),
                "an explicitly set output directory is used as given");
    }

    @Test
    void existingOutputDirectoryIsUsedAsIs(@TempDir Path tmp) throws Exception {
        Path output = Files.createDirectory(tmp.resolve("out"));
        Files.writeString(output.resolve("keep.txt"), "x");
        Properties props = props(tmp, output.toString());

        assertTrue(GIANIMacroExecutor.prepareOutputDirectory(props));
        assertTrue(Files.exists(output.resolve("keep.txt")));
        assertEquals(output.toString(), props.getProperty(GianiDefaultParams.OUTPUT_DIR_LABEL));
    }

    /** A file in the way cannot become a folder: refuse rather than run and fail at the end. */
    @Test
    void outputPathThatIsAFileIsRefused(@TempDir Path tmp) throws Exception {
        Path file = Files.writeString(tmp.resolve("not_a_folder"), "x");

        assertFalse(GIANIMacroExecutor.prepareOutputDirectory(props(tmp, file.toString())));
    }

    /** Blank means "not set": use the wizard's default, a new folder beside the input. */
    @Test
    void blankOutputDirectoryGetsTheWizardDefaultBesideTheInput(@TempDir Path tmp) {
        Properties props = props(tmp, "");

        assertTrue(GIANIMacroExecutor.prepareOutputDirectory(props));
        Path chosen = Path.of(props.getProperty(GianiDefaultParams.OUTPUT_DIR_LABEL));
        assertTrue(Files.isDirectory(chosen), "the default folder must be created: " + chosen);
        assertEquals(tmp.toAbsolutePath(), chosen.toAbsolutePath().getParent(), "default folder sits beside the input");
        assertTrue(chosen.getFileName().toString().startsWith(GianiDefaultParams.TITLE),
                "default folder is named after the title, as in the wizard: " + chosen.getFileName());
    }
}

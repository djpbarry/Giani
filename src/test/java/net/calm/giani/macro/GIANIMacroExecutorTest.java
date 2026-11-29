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

import net.calm.giani.gianiparams.DeprecatedProps;
import net.calm.giani.gianiparams.GianiDefaultParams;
import org.junit.jupiter.api.Test;

import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * The macro function {@code Ext.setProperty} must accept a parameter under a deprecated name
 * and store it under the current one. Before 3.17.3 it stored whatever name it
 * was given, so a macro written before a rename (e.g. "Localise Spots", renamed
 * "Detect Spots" in 3.16.0) set a key nothing reads and the setting was lost
 * without warning. Calls go through {@code handleExtension}, as a macro's do.
 */
class GIANIMacroExecutorTest {

    private static Properties set(String name, String value) {
        GIANIMacroExecutor executor = new GIANIMacroExecutor();
        executor.handleExtension("setProperty", new Object[]{name, value});
        return executor.getProperties();
    }

    @Test
    void deprecatedNameIsStoredUnderItsCurrentName() {
        Properties props = set(DeprecatedProps.LOCALISE_SPOTS_3_15, "true");

        assertEquals("true", props.getProperty(GianiDefaultParams.LOCALISE_SPOTS));
        assertFalse(props.containsKey(DeprecatedProps.LOCALISE_SPOTS_3_15),
                "the deprecated name must not be stored, or it is saved back into properties.xml");
    }

    @Test
    void currentNameIsStoredUnchanged() {
        Properties props = set(GianiDefaultParams.LOCALISE_SPOTS, "true");

        assertEquals("true", props.getProperty(GianiDefaultParams.LOCALISE_SPOTS));
    }

    @Test
    void perChannelDeprecatedNameKeepsItsChannelSuffix() {
        Properties props = set(DeprecatedProps.FOCI_MAXIMA_DETECT_BLOBS + "2", "false");

        assertEquals("false", props.getProperty(GianiDefaultParams.FOCI_MAXIMA_DETECT_BLOBS + "2"));
        assertFalse(props.containsKey(DeprecatedProps.FOCI_MAXIMA_DETECT_BLOBS + "2"));
    }

    /**
     * The pre-3.16 radius name is a prefix of its older "(µm)" form, so the
     * older form must be matched by its own, longer entry, not translated into
     * "Approximate Nuclear Radius (µm)".
     */
    @Test
    void longestDeprecatedNameWins() {
        Properties props = set(DeprecatedProps.BLOB_NUC_RAD_LABEL, "7.5");

        assertEquals("7.5", props.getProperty(GianiDefaultParams.BLOB_NUC_RAD_LABEL));
        assertFalse(props.containsKey(GianiDefaultParams.BLOB_NUC_RAD_LABEL + " (µm)"));
    }

    @Test
    void unrelatedNameIsStoredUnchanged() {
        Properties props = set("Some Name GIANI Does Not Know", "x");

        assertEquals("x", props.getProperty("Some Name GIANI Does Not Know"));
    }
}

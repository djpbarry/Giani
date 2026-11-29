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

import java.util.Properties;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The 3.16.0 and 3.18.0 renames (I3 Step 4, groups 1 and 2): every name a
 * saved {@code properties.xml} could hold must still land on the current name
 * with its value, and the old key must be gone.
 */
class ParameterRenameMigrationTest {

    private static final char MICRO = 'µ';

    private static Properties migrate(String oldKey, String value) {
        Properties saved = new Properties();
        saved.setProperty(oldKey, value);
        GianiDefaultParams.updateDeprecatedProps(saved);
        return saved;
    }

    private static void assertMoved(String oldKey, String newKey) {
        Properties result = migrate(oldKey, "42");
        assertEquals("42", result.getProperty(newKey), "'" + oldKey + "' should become '" + newKey + "'");
        assertFalse(result.containsKey(oldKey), "'" + oldKey + "' must not survive");
        assertEquals(1, result.size(), "migration must leave exactly one key, got " + result.stringPropertyNames());
    }

    @Test
    void currentLabelsAreThoseOnScreen() {
        assertEquals("Approximate Nuclear Radius", GianiDefaultParams.BLOB_NUC_RAD_LABEL);
        assertEquals("Simple Detection Threshold", GianiDefaultParams.BLOB_NUC_NOISE_TOL_LABEL);
        assertEquals("Advanced Detection Threshold", GianiDefaultParams.NUC_MAXIMA_DETECT_HESSIAN_THRESH);
        assertEquals("Minimum Nuclear Radius", GianiDefaultParams.NUC_MAXIMA_DETECT_HESSIAN_START_SCALE);
        assertEquals("Downsampling Factor (speed-up)", GianiDefaultParams.NUC_TOP_HAT_DOWNSIZE_FACTOR_LABEL);
        assertEquals("Detect Spots", GianiDefaultParams.LOCALISE_SPOTS);
        assertEquals("Location of ilastik Installation", GianiDefaultParams.ILASTIK_DIRECTORY);
        assertEquals("Select Channel to Use in ilastik Output", GianiDefaultParams.ILASTIK_INPUT_CHANNEL);
        assertEquals("Probability Threshold for ilastik Output", GianiDefaultParams.ILASTIK_THRESHOLD);
        assertEquals("Filter Radius to Smooth ilastik Output", GianiDefaultParams.ILASTIK_SMOOTHING);
    }

    /**
     * Simple and advanced detectors have separate thresholds with different
     * meanings and separate text fields; one shared key would make them
     * overwrite each other, so they must stay distinct.
     */
    @Test
    void simpleAndAdvancedThresholdsAreDistinctKeys() {
        assertNotEquals(GianiDefaultParams.BLOB_NUC_NOISE_TOL_LABEL,
                GianiDefaultParams.NUC_MAXIMA_DETECT_HESSIAN_THRESH);

        Properties saved = new Properties();
        saved.setProperty("Quality of Simple Nuclear Centroid Detections", "500");
        saved.setProperty("Quality of Advanced Nuclear Centroid Detections", "30");
        GianiDefaultParams.updateDeprecatedProps(saved);

        assertEquals("500", saved.getProperty(GianiDefaultParams.BLOB_NUC_NOISE_TOL_LABEL));
        assertEquals("30", saved.getProperty(GianiDefaultParams.NUC_MAXIMA_DETECT_HESSIAN_THRESH));
    }

    @Test
    void migratesNamesUsedBy3151() {
        assertMoved("Nuclear Radius for Simple Centroid Detection", GianiDefaultParams.BLOB_NUC_RAD_LABEL);
        assertMoved("Quality of Simple Nuclear Centroid Detections", GianiDefaultParams.BLOB_NUC_NOISE_TOL_LABEL);
        assertMoved("Quality of Advanced Nuclear Centroid Detections", GianiDefaultParams.NUC_MAXIMA_DETECT_HESSIAN_THRESH);
        assertMoved("Minimum Nuclear Radius for Advanced Centroid Detection",
                GianiDefaultParams.NUC_MAXIMA_DETECT_HESSIAN_START_SCALE);
        assertMoved("Downsizing Factor for Top Hat Filter for Nuclear Channel",
                GianiDefaultParams.NUC_TOP_HAT_DOWNSIZE_FACTOR_LABEL);
        assertMoved("Localise Spots", GianiDefaultParams.LOCALISE_SPOTS);
        assertMoved("Location of ilastik installation", GianiDefaultParams.ILASTIK_DIRECTORY);
        assertMoved("Select channel to use in ilastik output", GianiDefaultParams.ILASTIK_INPUT_CHANNEL);
        assertMoved("Probability threshold for ilastik output", GianiDefaultParams.ILASTIK_THRESHOLD);
        assertMoved("Filter radius to smooth ilastik output", GianiDefaultParams.ILASTIK_SMOOTHING);
    }

    @Test
    void migratesPerChannelIlastikNames() {
        assertMoved("Location of ilastik installation for Channel 2", GianiDefaultParams.ILASTIK_DIRECTORY + " for Channel 2");
        assertMoved("Select channel to use in ilastik output for Channel 0",
                GianiDefaultParams.ILASTIK_INPUT_CHANNEL + " for Channel 0");
        assertMoved("Probability threshold for ilastik output for Channel 9",
                GianiDefaultParams.ILASTIK_THRESHOLD + " for Channel 9");
        assertMoved("Filter radius to smooth ilastik output for Channel 1",
                GianiDefaultParams.ILASTIK_SMOOTHING + " for Channel 1");
        assertEquals("Location of ilastik Installation for Channel 2",
                GianiDefaultParams.BLOB_CHAN_ILASTIK_DIRECTORY + "2");
    }

    /**
     * Names from before 3.2.x carried a unit suffix. The old and new short
     * names are prefixes of those, so a careless prefix match would produce
     * {@code "Approximate Nuclear Radius (µm)"} instead of the current key.
     */
    @Test
    void migratesEarlierGenerationNamesStraightToTheCurrentOnes() {
        assertMoved(String.format("Nuclear Radius for Simple Centroid Detection (%cm)", MICRO),
                GianiDefaultParams.BLOB_NUC_RAD_LABEL);
        assertMoved(String.format("Minimum Nuclear Radius for Advanced Centroid Detection (%cm)", MICRO),
                GianiDefaultParams.NUC_MAXIMA_DETECT_HESSIAN_START_SCALE);
        assertMoved("Threshold for Simple Nuclear Centroid Detection", GianiDefaultParams.BLOB_NUC_NOISE_TOL_LABEL);
        assertMoved("Threshold for Advanced Nuclear Centroid Detection",
                GianiDefaultParams.NUC_MAXIMA_DETECT_HESSIAN_THRESH);
    }

    @Test
    void currentNameWinsWhenAFileHoldsBothSpellings() {
        Properties saved = new Properties();
        saved.setProperty("Localise Spots", "false");
        saved.setProperty(GianiDefaultParams.LOCALISE_SPOTS, "true");
        GianiDefaultParams.updateDeprecatedProps(saved);
        assertEquals("true", saved.getProperty(GianiDefaultParams.LOCALISE_SPOTS));
        assertFalse(saved.containsKey("Localise Spots"));
    }

    // ---- 3.18.0 renames (I3 Step 4, group 2) ----

    @Test
    void group2CurrentLabelsAreThoseOnScreen() {
        assertEquals("Channel for Finding Nuclei", GianiDefaultParams.BLOB_NUC_CHAN_SELECT_LABEL);
        assertEquals("Channel for Segmenting Nuclei", GianiDefaultParams.NUC_SEG_CHAN_SELECT_LABEL);
        assertEquals("Channel for Segmenting Cells", GianiDefaultParams.CELL_SEG_CHAN_SELECT_LABEL);
        assertEquals("Channels to Measure", GianiDefaultParams.CHAN_FOR_MEASURE);
        assertEquals("Choose a Method to Detect Spots in Channel ",
                GianiDefaultParams.BLOB_CHAN_CENTROID_LOCALISATION_METHOD);
        assertEquals("Grey Level Thresholding for Spots in Channel ", GianiDefaultParams.BLOB_CHAN_DETECT_THRESHOLD);
        assertEquals("Threshold Method for Spot Detection for Channel ", GianiDefaultParams.BLOB_CHAN_SEG_THRESH_METHOD);
    }

    @Test
    void migratesNamesUsedBy317() {
        assertMoved("Nuclear Channel", GianiDefaultParams.BLOB_NUC_CHAN_SELECT_LABEL);
        assertMoved("Channel for Nuclear Segmentation", GianiDefaultParams.NUC_SEG_CHAN_SELECT_LABEL);
        assertMoved("Channel for Cell Segmentation", GianiDefaultParams.CELL_SEG_CHAN_SELECT_LABEL);
        assertMoved("Select Channels to Measure", GianiDefaultParams.CHAN_FOR_MEASURE);
    }

    @Test
    void migratesPerChannelSpotNamesUsedBy317() {
        assertMoved("Choose a Method to Detect Blobs in Channel 0",
                GianiDefaultParams.BLOB_CHAN_CENTROID_LOCALISATION_METHOD + "0");
        assertMoved("Grey Level Thresholding for Blobs in Channel 4",
                GianiDefaultParams.BLOB_CHAN_DETECT_THRESHOLD + "4");
        assertMoved("Threshold Method for Blob Detection for Channel 9",
                GianiDefaultParams.BLOB_CHAN_SEG_THRESH_METHOD + "9");
    }

    /**
     * The old key {@code "Nuclear Channel"} also appears inside current keys
     * such as {@code "Filter Radius for Nuclear Channel"}. Migration matches
     * deprecated names only at the start of a key, so those must be left
     * alone.
     */
    @Test
    void oldNuclearChannelKeyDoesNotTouchKeysThatMerelyContainIt() {
        Properties saved = new Properties();
        saved.setProperty("Nuclear Channel", "1");
        saved.setProperty(GianiDefaultParams.NUC_FILT_RAD_LABEL, "2.0");
        saved.setProperty(GianiDefaultParams.NUC_TOP_HAT_FILT_RAD_LABEL, "10.0");
        GianiDefaultParams.updateDeprecatedProps(saved);

        assertEquals("1", saved.getProperty(GianiDefaultParams.BLOB_NUC_CHAN_SELECT_LABEL));
        assertEquals("2.0", saved.getProperty("Filter Radius for Nuclear Channel"));
        assertEquals("10.0", saved.getProperty("Top Hat Filter Radius for Nuclear Channel"));
        assertEquals(3, saved.size());
    }

    /**
     * {@code "Detect Spots"} is a prefix of the per-channel
     * {@code "Detect Spots in Channel N"} keys; neither may be touched by the
     * other's migration.
     */
    @Test
    void detectSpotsToggleAndPerChannelKeysStayIndependent() {
        Properties saved = new Properties();
        saved.setProperty("Localise Spots", "true");
        saved.setProperty(GianiDefaultParams.BLOB_CHAN_SELECT_LABEL + "3", "true");
        GianiDefaultParams.updateDeprecatedProps(saved);
        assertEquals("true", saved.getProperty("Detect Spots"));
        assertEquals("true", saved.getProperty("Detect Spots in Channel 3"));
        assertEquals(2, saved.size());
    }
}

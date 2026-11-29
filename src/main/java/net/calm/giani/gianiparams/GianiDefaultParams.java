/*
 * Copyright (C) 2018 David Barry <david.barry at crick dot ac dot uk>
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

import ij.IJ;
import net.calm.iaclasslibrary.IO.PropertyWriter;
import net.calm.iaclasslibrary.UtilClasses.GenUtils;

import java.awt.*;
import java.io.File;
import java.util.Map;
import java.util.Properties;

/**
 * Stores all parameter names and values needed to run an instance of GIANI
 *
 * @author Dave Barry
 * @since 1.0.0
 */
public class GianiDefaultParams extends Properties {

    public static final String PREVIEW = "Preview";
    public static final String PREVIEW_MEASURE = "Preview Measures";
    public static final String HELP = "Help";
    public static final String INPUT_DIR_LABEL = "Input Directory";
    public static final String OUTPUT_DIR_LABEL = "Output Directory";
    public static final String SERIES_SELECT_LABEL = "Preview Series";
    public static final String INPUT_FILE_LABEL = "Preview File";
    public static final String PREVIEW_CHAN_SELECT_LABEL = "Preview Channel";
    public static final String BLOB_NUC_CHAN_SELECT_LABEL = "Nuclear Channel";
    public static final String BLOB_CHAN_SELECT_LABEL = "Detect Spots in Channel ";
    public static final String NUC_FILT_RAD_LABEL = "Filter Radius for Nuclear Channel";
    public static final String NUC_TOP_HAT_FILT_RAD_LABEL = "Top Hat Filter Radius for Nuclear Channel";
    public static final String NUC_TOP_HAT_DOWNSIZE_FACTOR_LABEL = "Downsampling Factor (speed-up)";
    public static final String BLOB_NUC_NOISE_TOL_LABEL = "Simple Detection Threshold";
    public static final String BLOB_NUC_RAD_LABEL = "Approximate Nuclear Radius";
    public static final String BLOB_CHAN_NOISE_TOL_LABEL = "Quality of Simple Spot Detections in Channel ";
    public static final String BLOB_CHAN_RAD_LABEL = "Radius for Simple Spot Detection in Channel ";
    public static final String NUC_SEG_THRESH_LABEL = "Threshold Method for Nuclear Segmentation";
    public static final String NUC_SEG_CHAN_SELECT_LABEL = "Channel for Nuclear Segmentation";
    public static final String CELL_FILT_RAD_LABEL = "Filter Radius for Cell Channel";
    public static final String CELL_SEG_THRESH_LABEL = "Threshold Method for Cell Segmentation";
    public static final String CELL_SEG_CHAN_SELECT_LABEL = "Channel for Cell Segmentation";
    public static final String CHAN_FOR_MEASURE = "Select Channels to Measure";
    public static final String NUC_VOL_MARKER = "Nuclear Volume Marker";
    public static final String NUC_MEM_MARKER = "Nuclear Membrane Marker";
    public static final String CELL_VOL_MARKER = "Cell Volume Marker";
    public static final String CELL_MEM_MARKER = "Cell Membrane Marker";
    public static final String NUC_DIST_WEIGHTING = "Nuclear Distance Weighting";
    public static final String CELL_DIST_WEIGHTING = "Cell Distance Weighting";
    public static final String FOCI_DIST_WEIGHTING = "Distance Weighting for Channel ";
    public static final String LOCALISE_SPOTS = "Detect Spots";
    public static final String NUC_MAXIMA_DETECT_BLOBS = "Simple Nuclear Centroid Detector";
    public static final String NUC_MAXIMA_DETECT_HESSIAN_THRESH = "Advanced Detection Threshold";
    public static final String NUC_MAXIMA_DETECT_HESSIAN = "Advanced Nuclear Centroid Detector";
    public static final String NUC_MAXIMA_DETECT_HESSIAN_START_SCALE = "Minimum Nuclear Radius";
    public static final String NUC_MAXIMA_DETECT_HESSIAN_ABS = "Absolute Nuclear Hessian Detection";
    public static final String FOCI_MAXIMA_DETECT_BLOBS = "Simple Spot Detector for Channel ";
    public static final String FOCI_MAXIMA_DETECT_HESSIAN_MAXIMA = "Advanced Spot Detector for Channel ";
    public static final String FOCI_MAXIMA_DETECT_HESSIAN_THRESH = "Quality of Advanced Spot Detections in Channel ";
    public static final String FOCI_MAXIMA_DETECT_HESSIAN_MIN_SIZE = "Minimum Spot Radius for Advanced Detection in Channel ";
    public static final String FOCI_MAXIMA_DETECT_HESSIAN_ABS = "Absolute Hessian Detection for Channel ";
    public static final String HELP_ERROR_MESSAGE = "Error: Can't open online help docs.";
    public static final String SPECIFIC_SERIES = "Specific Series";
    public static final String PROCESS_ALL_TIMEPOINTS = "Process All Timepoints";
    public static final String TIME_SELECT = "Specific Timepoint";
    public static final String TRACK_LINEAGE = "Track Lineage";
    public static final String TRACK_LINKING_DISTANCE = "Linking Distance";
    public static final String TRACK_MAX_FRAME_GAP = "Max Missing Timepoints";
    /*
     * Display-only labels for the TrackingPanel's unbound controls. Unlike every
     * other constant here these are NOT parameter keys: the controls they label
     * are deliberately hidden from PropertyExtractor, and TrackingPanel maps
     * them onto PROCESS_ALL_TIMEPOINTS / TIME_SELECT / TRACK_LINKING_DISTANCE.
     * They live here so GIANIParamInfos can key its tooltips off them without
     * the gianiparams package depending on the ui package.
     */
    public static final String TIMEPOINTS_MODE_LABEL = "Timepoints to Analyse";
    public static final String TIMEPOINT_LABEL = "Timepoint";
    public static final String LINKING_MODE_LABEL = "Linking Distance";
    public static final String LINKING_VALUE_LABEL = "Max Linking Distance";
    public static final String APP_TITLE = "GIANI";
    public static final String TITLE = getTitleWithVersion();
    public static final String NUC_GAUSS_FILTER_TITLE = "Smooth Nuclear Channel";
    public static final String NUC_CENTROID_LOCALISATION_TITLE = "Detect Nuclear Centres";
    public static final String NUC_TOP_HAT_TITLE = "Remove Background in Nuclear Channel";
    public static final String NUC_SEG_TITLE = "Segment Nuclei";
    public static final String CELL_GAUSS_FILTER_TITLE = "Smooth Cell Channel";
    public static final String CELL_SEG_TITLE = "Segment Cells";
    public static final String FOCI_CENTROID_LOCALISATION_TITLE = "Detect Spots in Channel ";
    /*
     * Headings of the panels that had none (I3 Step 3b). Like the other *_TITLE
     * constants these are display text only: each is shown by a JLabel that does
     * not setLabelFor a control, so PropertyExtractor never reads it as a key.
     */
    public static final String SELECT_INPUT_TITLE = "Select Input";
    public static final String TRACKING_TITLE = "Timelapse and Tracking";
    public static final String MEASURE_TITLE = "Measure";
    public static final String RUN_TITLE = "Ready to Run";
    public static final String LOAD_PARAMETERS = "Load Parameters";
    public static final Font TITLE_FONT = new java.awt.Font("Segoe UI Semibold", 1, 14);
    public static final String UNITS = "Units";
    public static final String ENABLE_TOP_HAT_FILTER = "Enable Top Hat Filtering";
    public static final String NUC_CENTROID_LOCALISATION_METHOD = "Choose a Method to Detect Nuclei";
    public static final String NUC_MAXIMA_DETECT_STARDIST = "StarDist (beta)";
    public static final String STARDIST_PROB_THRESH = "StarDist Probability Threshold";
    public static final String STARDIST_OVERLAP_THRESH = "StarDist Overlap Threshold";
    public static final String STARDIST_ENV_DIRECTORY = "Location of StarDist Virtual Environment";
    public static final String STARDIST_MODEL_DIRECTORY = "Location of StarDist Model";
    public static final String STARDIST_TILE_XY = "Number of Tile Divisions in X and Y";
    public static final String STARDIST_TILE_Z = "Number of Tile Divisions in Z";
    public static final String NUC_DETECT_MODE = "Detection Method";
    public static final String NUC_MAXIMA_DETECT_ILASTIK = "ilastik (beta)";
    public static final String ILASTIK_PROJECT_FILE = "Location of ilastik Project File";
    public static final String ILASTIK_INPUT_CHANNEL = "Select Channel to Use in ilastik Output";
    public static final String ILASTIK_DIRECTORY = "Location of ilastik Installation";
    public static final String ILASTIK_THRESHOLD = "Probability Threshold for ilastik Output";
    public static final String ILASTIK_SMOOTHING = "Filter Radius to Smooth ilastik Output";
    public static final String BLOB_CHAN_MAXIMA_DETECT_STARDIST = "StarDist (beta) for Channel ";
    public static final String BLOB_CHAN_STARDIST_OVERLAP_THRESH = "StarDist Overlap Threshold for Channel ";
    public static final String BLOB_CHAN_STARDIST_PROB_THRESH = "StarDist Probability Threshold for Channel ";
    public static final String BLOB_CHAN_STARDIST_ENV_DIRECTORY = "Location of StarDist Virtual Environment for Channel ";
    public static final String BLOB_CHAN_STARDIST_MODEL_DIRECTORY = "Location of StarDist Model for Channel ";
    public static final String BLOB_CHAN_STARDIST_TILE_XY = GianiDefaultParams.STARDIST_TILE_XY + " for Channel ";
    public static final String BLOB_CHAN_STARDIST_TILE_Z = GianiDefaultParams.STARDIST_TILE_Z + " for Channel ";
    public static final String BLOB_CHAN_ILASTIK_PROJECT_FILE = GianiDefaultParams.ILASTIK_PROJECT_FILE + " for Channel ";
    public static final String BLOB_CHAN_ILASTIK_DIRECTORY = GianiDefaultParams.ILASTIK_DIRECTORY + " for Channel ";
    public static final String BLOB_CHAN_ILASTIK_INPUT_CHANNEL = GianiDefaultParams.ILASTIK_INPUT_CHANNEL + " for Channel ";
    public static final String BLOB_CHAN_NUC_MAXIMA_DETECT_ILASTIK = GianiDefaultParams.NUC_MAXIMA_DETECT_ILASTIK + " for Channel ";
    public static final String BLOB_CHAN_ILASTIK_THRESHOLD = GianiDefaultParams.ILASTIK_THRESHOLD + " for Channel ";
    public static final String BLOB_CHAN_ILASTIK_SMOOTHING = GianiDefaultParams.ILASTIK_SMOOTHING + " for Channel ";
    public static final String BLOB_CHAN_CENTROID_LOCALISATION_METHOD = "Choose a Method to Detect Blobs in Channel ";
    public static final String NUC_MAXIMA_DETECT_THRESHOLD = "Grey Level Thresholding";
    public static final String NUC_MAXIMA_SEG_THRESH_METHOD = "Threshold Method for Nuclear Centroid Detection";
    public static final String BLOB_CHAN_DETECT_THRESHOLD = "Grey Level Thresholding for Blobs in Channel ";
    public static final String BLOB_CHAN_SEG_THRESH_METHOD = "Threshold Method for Blob Detection for Channel ";
    public static final int MAX_CHANNELS = 10;

    /**
     * Initialises an instance of GianiDefaultParams with most parameters set to
     * zero
     */
    public GianiDefaultParams() {
        initialise();
    }

    private void initialise() {
        this.setProperty(INPUT_DIR_LABEL, System.getProperty("user.home"));
        this.setProperty(OUTPUT_DIR_LABEL, "");
        this.setProperty(SERIES_SELECT_LABEL, "0");
        this.setProperty(INPUT_FILE_LABEL, "0");
        this.setProperty(PREVIEW_CHAN_SELECT_LABEL, "0");
        this.setProperty(BLOB_NUC_CHAN_SELECT_LABEL, "0");
        // Per-channel spot defaults are not set here: those constants are key
        // *prefixes* ("... in Channel "), and the real per-channel keys get
        // their defaults from PipelineBuilder.setDefaultFociParams.
        this.setProperty(NUC_FILT_RAD_LABEL, "1.0");
        this.setProperty(NUC_TOP_HAT_FILT_RAD_LABEL, "10.0");
        this.setProperty(NUC_TOP_HAT_DOWNSIZE_FACTOR_LABEL, "1.0");
        this.setProperty(BLOB_NUC_NOISE_TOL_LABEL, "0.0");
        this.setProperty(BLOB_NUC_RAD_LABEL, "5.0");
        this.setProperty(NUC_SEG_THRESH_LABEL, "Default");
        this.setProperty(NUC_SEG_CHAN_SELECT_LABEL, "0");
        this.setProperty(CELL_FILT_RAD_LABEL, "1.0");
        this.setProperty(CELL_SEG_THRESH_LABEL, "Default");
        this.setProperty(CELL_SEG_CHAN_SELECT_LABEL, "0");
        this.setProperty(CHAN_FOR_MEASURE, "0");
        this.setProperty(NUC_VOL_MARKER, "true");
        this.setProperty(NUC_MEM_MARKER, "false");
        this.setProperty(CELL_VOL_MARKER, "true");
        this.setProperty(CELL_MEM_MARKER, "false");
        this.setProperty(NUC_DIST_WEIGHTING, "0.5");
        this.setProperty(CELL_DIST_WEIGHTING, "0.5");
        this.setProperty(LOCALISE_SPOTS, "false");
        this.setProperty(NUC_MAXIMA_DETECT_HESSIAN_THRESH, "0.0");
        this.setProperty(NUC_MAXIMA_DETECT_BLOBS, "true");
        this.setProperty(NUC_MAXIMA_DETECT_HESSIAN, "false");
        this.setProperty(NUC_MAXIMA_DETECT_HESSIAN_START_SCALE, "5.0");
        this.setProperty(NUC_MAXIMA_SEG_THRESH_METHOD, "Default");
        this.setProperty(NUC_MAXIMA_DETECT_HESSIAN_ABS, "false");
        this.setProperty(NUC_DETECT_MODE, NUC_MAXIMA_DETECT_BLOBS);
        this.setProperty(NUC_MAXIMA_DETECT_THRESHOLD, "false");
        this.setProperty(SPECIFIC_SERIES, "-1");
        this.setProperty(PROCESS_ALL_TIMEPOINTS, "false");
        this.setProperty(TIME_SELECT, "-1");
        this.setProperty(TRACK_LINEAGE, "true");
        this.setProperty(TRACK_LINKING_DISTANCE, "-1");
        this.setProperty(TRACK_MAX_FRAME_GAP, "2");
        this.setProperty(UNITS, String.format("%cm", IJ.micronSymbol));
        this.setProperty(ENABLE_TOP_HAT_FILTER, "true");
        this.setProperty(NUC_MAXIMA_DETECT_STARDIST, "false");
        this.setProperty(STARDIST_PROB_THRESH, "0.75");
        this.setProperty(STARDIST_OVERLAP_THRESH, "0.6");
        this.setProperty(STARDIST_ENV_DIRECTORY, System.getProperty("user.home"));
        this.setProperty(STARDIST_MODEL_DIRECTORY, System.getProperty("user.home"));
        this.setProperty(STARDIST_TILE_XY, "8");
        this.setProperty(STARDIST_TILE_Z, "2");
        this.setProperty(NUC_MAXIMA_DETECT_ILASTIK, "false");
        this.setProperty(ILASTIK_PROJECT_FILE, System.getProperty("user.home"));
        this.setProperty(ILASTIK_DIRECTORY, System.getProperty("user.home"));
        this.setProperty(ILASTIK_INPUT_CHANNEL, "0");
        this.setProperty(ILASTIK_THRESHOLD, "0.75");
        this.setProperty(ILASTIK_SMOOTHING, "1.0");
    }

    /**
     * Set the output directory based on the input directory and store it in the
     * Properties
     *
     * @param props contains the input directory and will contain the location
     *              of the output directory on exiting
     * @param label if not null, the output directory will contain this label
     * @return true if output directory has been successfully set, false
     * otherwise
     */
    public static boolean setOutputDirectory(Properties props, String label, String ref) {
        File refFile;
        if (ref != null) {
            refFile = new File(ref);
        } else {
            refFile = new File(props.getProperty(GianiDefaultParams.INPUT_DIR_LABEL));
        }
        String parent;
        if (refFile.isDirectory()) {
            parent = refFile.getAbsolutePath();
        } else {
            parent = refFile.getParent();
        }
        if (label != null) {
            props.setProperty(GianiDefaultParams.OUTPUT_DIR_LABEL, String.format("%s%s%s_%s", parent, File.separator, GianiDefaultParams.TITLE, label));
        } else {
            props.setProperty(GianiDefaultParams.OUTPUT_DIR_LABEL, String.format("%s%s%s", parent, File.separator, GianiDefaultParams.TITLE));
        }
        String outputDirectoryName = GenUtils.openResultsDirectory(props.getProperty(GianiDefaultParams.OUTPUT_DIR_LABEL));
        if (outputDirectoryName == null) {
            return false;
        }
        props.setProperty(GianiDefaultParams.OUTPUT_DIR_LABEL, outputDirectoryName);
        return true;
    }

    /**
     * Builds the versioned application title from the {@code Implementation-Version}
     * entry that the build writes into the JAR manifest (via {@code pom-scijava}),
     * so the title no longer depends on the JAR's filename. Falls back to
     * {@link #APP_TITLE} when no manifest version is available (e.g. running from
     * {@code target/classes} in tests or an IDE).
     */
    protected static String getTitleWithVersion() {
        Package pkg = GianiDefaultParams.class.getPackage();
        return titleFor(pkg == null ? null : pkg.getImplementationVersion());
    }

    static String titleFor(String version) {
        if (version == null || version.isBlank()) {
            return APP_TITLE;
        }
        return String.format("%s-%s", APP_TITLE, version.trim());
    }

    /**
     * Loads a saved parameter file into {@code props} and migrates any
     * deprecated parameter names to their current equivalents. Every loading
     * path (GUI, headless CLI, macro) must use this rather than calling
     * {@link PropertyWriter#loadProperties} directly, so old property files
     * behave the same everywhere.
     *
     * @param props the properties to populate
     * @param title the title passed through to {@link PropertyWriter}
     * @param file  the saved parameter file (e.g. {@code properties.xml})
     * @throws Exception if the file cannot be read or parsed
     */
    public static void loadProperties(Properties props, String title, File file) throws Exception {
        // Migrate the file's own contents *before* merging them over props.
        // props is usually pre-populated with defaults, so migrating after the
        // merge cannot tell an explicit current-name value from a default, and
        // a stale deprecated key would always win.
        Properties loaded = new Properties();
        PropertyWriter.loadProperties(loaded, title, file);
        updateDeprecatedProps(loaded);
        removeBarePerChannelKeys(loaded);
        removeBlankMaxMissing(loaded);
        props.putAll(loaded);
        DeprecatedProps.mapControlChanges(props);
    }

    /**
     * Drops a blank {@link #TRACK_MAX_FRAME_GAP}. The Tracking panel saved it
     * as an empty string from 3.14.0 until 3.14.16, so every file written by
     * those versions carries one; loading it over the default of 2 left an empty
     * field, a "not a parsable integer" fallback in the log, and a blank saved
     * again. A blank is not a value, so the default stands. Only this key is
     * treated so: a blank elsewhere may be deliberate.
     *
     * @param props the parameters loaded from a file, in place
     */
    static void removeBlankMaxMissing(Properties props) {
        String value = props.getProperty(TRACK_MAX_FRAME_GAP);
        if (value != null && value.isBlank()) {
            props.remove(TRACK_MAX_FRAME_GAP);
        }
    }

    /**
     * Removes keys that are a per-channel prefix with no channel number, such
     * as {@code "Radius for Simple Spot Detection in Channel "}. Before 3.14.9
     * the defaults stored three of these, so every saved {@code properties.xml}
     * carries them (some under deprecated names, which migration maps onto
     * the current prefix). Nothing reads them, since every per-channel key has
     * its channel number appended, so dropping them on load lets an old file
     * heal on its next save.
     *
     * @param props the parameters to clean, in place
     */
    static void removeBarePerChannelKeys(Properties props) {
        props.stringPropertyNames().stream()
                .filter(GianiDefaultParams::isBarePerChannelKey)
                .forEach(props::remove);
    }

    /**
     * @return {@code true} if {@code key} is a per-channel prefix with no
     * channel number. All per-channel prefixes end in {@code "Channel "};
     * {@code GianiDefaultParamsTest} checks no complete key does.
     */
    static boolean isBarePerChannelKey(String key) {
        return key.endsWith("Channel ");
    }

    /**
     * Migrates deprecated parameter names in {@code props} to their current
     * names, in place. Intended to be applied to the contents of a single saved
     * file, before they are merged over defaults (see
     * {@link #loadProperties}).
     * <ul>
     * <li>If only the deprecated name is present, its value moves to the
     * current name.</li>
     * <li>If both are present (a file saved by a version that migrated without
     * removing the old key), the current name's value is kept: it is the one
     * the user last saw and set.</li>
     * <li>The deprecated key is always removed, so it is never written back
     * into a saved file and cannot override the user's choice on a later
     * load.</li>
     * </ul>
     * Deprecated names are matched as prefixes, so per-channel suffixed names
     * (e.g. {@code "... in Channel 2"}) are migrated too.
     *
     * @param props the parameters to update
     */
    public static void updateDeprecatedProps(Properties props) {
        for (String propName : props.stringPropertyNames()) {
            String updatedPropName = currentName(propName);
            if (!updatedPropName.equals(propName)) {
                if (!props.containsKey(updatedPropName)) {
                    props.setProperty(updatedPropName, props.getProperty(propName));
                }
                props.remove(propName);
            }
        }
    }

    /**
     * Returns the current name for a parameter name, translating it if it is a
     * deprecated name (or a per-channel name built on one), or returning it
     * unchanged otherwise. This is the single rule shared by file loading
     * ({@link #updateDeprecatedProps}) and the macro API
     * ({@code Ext.GIANI.setProperty}), so a renamed parameter is accepted under
     * its old name everywhere.
     *
     * @param propName a parameter name, possibly deprecated
     * @return the current name for {@code propName}
     */
    public static String currentName(String propName) {
        // Several deprecated names can be prefixes of one another (a name
        // and its older "(µm)" form), so use the longest match; the first
        // in HashMap order would give e.g. "Approximate Nuclear Radius (µm)".
        Map.Entry<String, String> best = null;
        for (Map.Entry<String, String> entry : DeprecatedProps.getDepMap().entrySet()) {
            if (propName.startsWith(entry.getKey())
                    && (best == null || entry.getKey().length() > best.getKey().length())) {
                best = entry;
            }
        }
        return best == null ? propName : propName.replace(best.getKey(), best.getValue());
    }
}

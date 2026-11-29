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

import java.util.HashMap;
import java.util.Properties;

/**
 * Utility class containing old names for parameters
 *
 * @author Dave Barry
 * @since 3.2.1
 */
public class DeprecatedProps {

    public static final String BLOB_NUC_NOISE_TOL_LABEL = "Threshold for Simple Nuclear Centroid Detection";
    public static final String BLOB_CHAN_NOISE_TOL_LABEL = "Threshold for Simple Foci Detection in Channel ";
    public static final String NUC_SEG_THRESH_LABEL = "Threshold for Nuclear Segmentation";
    public static final String CELL_SEG_THRESH_LABEL = "Threshold for Cell Segmentation";
    public static final String NUC_MAXIMA_DETECT_HESSIAN_THRESH = "Threshold for Advanced Nuclear Centroid Detection";
    public static final String FOCI_MAXIMA_DETECT_HESSIAN_THRESH = "Threshold for Advanced Foci Detection in Channel ";
    public static final String BLOB_CHAN_NOISE_TOL_LABEL_2 = "Quality of Simple Foci Detections in Channel ";
    public static final String BLOB_CHAN_RAD_LABEL = String.format("Radius (%cm) for Simple Foci Detection in Channel ", IJ.micronSymbol);
    public static final String FOCI_MAXIMA_DETECT_BLOBS = "Simple Foci Detector for Channel ";
    public static final String FOCI_MAXIMA_DETECT_HESSIAN_MAXIMA = "Advanced Foci Detector for Channel ";
    public static final String FOCI_MAXIMA_DETECT_HESSIAN_THRESH_2 = "Quality of Advanced Foci Detections in Channel ";
    public static final String FOCI_MAXIMA_DETECT_HESSIAN_MIN_SIZE = "Minimum Foci Radius for Advanced Detection in Channel ";
    public static final String FOCI_MAXIMA_DETECT_HESSIAN_MAX_SIZE = "Maximum Foci Radius for Advanced Detection in Channel ";
    public static final String FOCI_MAXIMA_DETECT_HESSIAN_SCALE_STEP = "Radius Step Size for Advanced Foci Detection in Channel ";
    public static final String FOCI_CENTROID_LOCALISATION_TITLE = "Blob Detection to Approximate Locations of Foci in Channel ";
    public static final String BLOB_NUC_RAD_LABEL = String.format("Nuclear Radius for Simple Centroid Detection (%cm)", IJ.micronSymbol);
    public static final String NUC_FILT_RAD_LABEL = String.format("Filter Radius for Nuclear Channel (%cm)", IJ.micronSymbol);
    public static final String NUC_TOP_HAT_FILT_RAD_LABEL = String.format("Top Hat Filter Radius for Nuclear Channel (%cm)", IJ.micronSymbol);
    public static final String BLOB_CHAN_RAD_LABEL_2 = String.format("Radius (%cm) for Simple Spot Detection in Channel ", IJ.micronSymbol);
    public static final String CELL_FILT_RAD_LABEL = String.format("Filter Radius for Cell Channel (%cm)", IJ.micronSymbol);
    public static final String NUC_MAXIMA_DETECT_HESSIAN_START_SCALE = String.format("Minimum Nuclear Radius for Advanced Centroid Detection (%cm)", IJ.micronSymbol);
    public static final String NUC_MAXIMA_DETECT_HESSIAN_STOP_SCALE = String.format("Maximum Nuclear Radius for Advanced Centroid Detection (%cm)", IJ.micronSymbol);
    public static final String NUC_MAXIMA_DETECT_HESSIAN_SCALE_STEP = String.format("Radius Step Size for Advanced Nuclear Centroid Detection (%cm)", IJ.micronSymbol);
    public static final String FOCI_MAXIMA_DETECT_FILTER_RAD = String.format("Filter Radius (%cm) for EDM Detector for Channel ", IJ.micronSymbol);
    public static final String TRACK_TIMELAPSE = "Track Timelapse";
    public static final String TRACK_MAX_FRAME_GAP = "Max Frame Gap";
    // Names used up to 3.15.1, renamed in 3.16.0 (I3 Step 4, group 1).
    public static final String BLOB_NUC_RAD_LABEL_3_15 = "Nuclear Radius for Simple Centroid Detection";
    public static final String BLOB_NUC_NOISE_TOL_LABEL_3_15 = "Quality of Simple Nuclear Centroid Detections";
    public static final String NUC_MAXIMA_DETECT_HESSIAN_THRESH_3_15 = "Quality of Advanced Nuclear Centroid Detections";
    public static final String NUC_MAXIMA_DETECT_HESSIAN_START_SCALE_3_15 = "Minimum Nuclear Radius for Advanced Centroid Detection";
    public static final String NUC_TOP_HAT_DOWNSIZE_FACTOR_LABEL_3_15 = "Downsizing Factor for Top Hat Filter for Nuclear Channel";
    public static final String LOCALISE_SPOTS_3_15 = "Localise Spots";
    public static final String ILASTIK_INPUT_CHANNEL_3_15 = "Select channel to use in ilastik output";
    public static final String ILASTIK_DIRECTORY_3_15 = "Location of ilastik installation";
    public static final String ILASTIK_THRESHOLD_3_15 = "Probability threshold for ilastik output";
    public static final String ILASTIK_SMOOTHING_3_15 = "Filter radius to smooth ilastik output";
    // Names used up to 3.17.x, renamed in 3.18.0 (I3 Step 4, group 2).
    public static final String BLOB_NUC_CHAN_SELECT_LABEL_3_17 = "Nuclear Channel";
    public static final String NUC_SEG_CHAN_SELECT_LABEL_3_17 = "Channel for Nuclear Segmentation";
    public static final String CELL_SEG_CHAN_SELECT_LABEL_3_17 = "Channel for Cell Segmentation";
    public static final String CHAN_FOR_MEASURE_3_17 = "Select Channels to Measure";
    public static final String BLOB_CHAN_CENTROID_LOCALISATION_METHOD_3_17 = "Choose a Method to Detect Blobs in Channel ";
    public static final String BLOB_CHAN_DETECT_THRESHOLD_3_17 = "Grey Level Thresholding for Blobs in Channel ";
    public static final String BLOB_CHAN_SEG_THRESH_METHOD_3_17 = "Threshold Method for Blob Detection for Channel ";

    protected static HashMap<String, String> getDepMap() {
        HashMap<String, String> map = new HashMap<>();
        map.put(DeprecatedProps.BLOB_NUC_NOISE_TOL_LABEL, GianiDefaultParams.BLOB_NUC_NOISE_TOL_LABEL);
        map.put(DeprecatedProps.BLOB_CHAN_NOISE_TOL_LABEL, GianiDefaultParams.BLOB_CHAN_NOISE_TOL_LABEL);
        map.put(DeprecatedProps.NUC_SEG_THRESH_LABEL, GianiDefaultParams.NUC_SEG_THRESH_LABEL);
        map.put(DeprecatedProps.CELL_SEG_THRESH_LABEL, GianiDefaultParams.CELL_SEG_THRESH_LABEL);
        map.put(DeprecatedProps.NUC_MAXIMA_DETECT_HESSIAN_THRESH, GianiDefaultParams.NUC_MAXIMA_DETECT_HESSIAN_THRESH);
        map.put(DeprecatedProps.FOCI_MAXIMA_DETECT_HESSIAN_THRESH, GianiDefaultParams.FOCI_MAXIMA_DETECT_HESSIAN_THRESH);
        map.put(DeprecatedProps.BLOB_CHAN_NOISE_TOL_LABEL_2, GianiDefaultParams.BLOB_CHAN_NOISE_TOL_LABEL);
        map.put(DeprecatedProps.BLOB_CHAN_RAD_LABEL, GianiDefaultParams.BLOB_CHAN_RAD_LABEL);
        map.put(DeprecatedProps.FOCI_MAXIMA_DETECT_BLOBS, GianiDefaultParams.FOCI_MAXIMA_DETECT_BLOBS);
        map.put(DeprecatedProps.FOCI_MAXIMA_DETECT_HESSIAN_MAXIMA, GianiDefaultParams.FOCI_MAXIMA_DETECT_HESSIAN_MAXIMA);
        map.put(DeprecatedProps.FOCI_MAXIMA_DETECT_HESSIAN_THRESH_2, GianiDefaultParams.FOCI_MAXIMA_DETECT_HESSIAN_THRESH);
        map.put(DeprecatedProps.FOCI_MAXIMA_DETECT_HESSIAN_MIN_SIZE, GianiDefaultParams.FOCI_MAXIMA_DETECT_HESSIAN_MIN_SIZE);
        map.put(DeprecatedProps.FOCI_CENTROID_LOCALISATION_TITLE, GianiDefaultParams.FOCI_CENTROID_LOCALISATION_TITLE);
        map.put(DeprecatedProps.BLOB_NUC_RAD_LABEL, GianiDefaultParams.BLOB_NUC_RAD_LABEL);
        map.put(DeprecatedProps.NUC_FILT_RAD_LABEL, GianiDefaultParams.NUC_FILT_RAD_LABEL);
        map.put(DeprecatedProps.NUC_TOP_HAT_FILT_RAD_LABEL, GianiDefaultParams.NUC_TOP_HAT_FILT_RAD_LABEL);
        map.put(DeprecatedProps.BLOB_CHAN_RAD_LABEL_2, GianiDefaultParams.BLOB_CHAN_RAD_LABEL);
        map.put(DeprecatedProps.CELL_FILT_RAD_LABEL, GianiDefaultParams.CELL_FILT_RAD_LABEL);
        map.put(DeprecatedProps.NUC_MAXIMA_DETECT_HESSIAN_START_SCALE, GianiDefaultParams.NUC_MAXIMA_DETECT_HESSIAN_START_SCALE);
        map.put(DeprecatedProps.TRACK_TIMELAPSE, GianiDefaultParams.PROCESS_ALL_TIMEPOINTS);
        map.put(DeprecatedProps.TRACK_MAX_FRAME_GAP, GianiDefaultParams.TRACK_MAX_FRAME_GAP);
        map.put(DeprecatedProps.BLOB_NUC_RAD_LABEL_3_15, GianiDefaultParams.BLOB_NUC_RAD_LABEL);
        map.put(DeprecatedProps.BLOB_NUC_NOISE_TOL_LABEL_3_15, GianiDefaultParams.BLOB_NUC_NOISE_TOL_LABEL);
        map.put(DeprecatedProps.NUC_MAXIMA_DETECT_HESSIAN_THRESH_3_15, GianiDefaultParams.NUC_MAXIMA_DETECT_HESSIAN_THRESH);
        map.put(DeprecatedProps.NUC_MAXIMA_DETECT_HESSIAN_START_SCALE_3_15, GianiDefaultParams.NUC_MAXIMA_DETECT_HESSIAN_START_SCALE);
        map.put(DeprecatedProps.NUC_TOP_HAT_DOWNSIZE_FACTOR_LABEL_3_15, GianiDefaultParams.NUC_TOP_HAT_DOWNSIZE_FACTOR_LABEL);
        map.put(DeprecatedProps.LOCALISE_SPOTS_3_15, GianiDefaultParams.LOCALISE_SPOTS);
        map.put(DeprecatedProps.ILASTIK_INPUT_CHANNEL_3_15, GianiDefaultParams.ILASTIK_INPUT_CHANNEL);
        map.put(DeprecatedProps.ILASTIK_DIRECTORY_3_15, GianiDefaultParams.ILASTIK_DIRECTORY);
        map.put(DeprecatedProps.ILASTIK_THRESHOLD_3_15, GianiDefaultParams.ILASTIK_THRESHOLD);
        map.put(DeprecatedProps.ILASTIK_SMOOTHING_3_15, GianiDefaultParams.ILASTIK_SMOOTHING);
        map.put(DeprecatedProps.BLOB_NUC_CHAN_SELECT_LABEL_3_17, GianiDefaultParams.BLOB_NUC_CHAN_SELECT_LABEL);
        map.put(DeprecatedProps.NUC_SEG_CHAN_SELECT_LABEL_3_17, GianiDefaultParams.NUC_SEG_CHAN_SELECT_LABEL);
        map.put(DeprecatedProps.CELL_SEG_CHAN_SELECT_LABEL_3_17, GianiDefaultParams.CELL_SEG_CHAN_SELECT_LABEL);
        map.put(DeprecatedProps.CHAN_FOR_MEASURE_3_17, GianiDefaultParams.CHAN_FOR_MEASURE);
        map.put(DeprecatedProps.BLOB_CHAN_CENTROID_LOCALISATION_METHOD_3_17, GianiDefaultParams.BLOB_CHAN_CENTROID_LOCALISATION_METHOD);
        map.put(DeprecatedProps.BLOB_CHAN_DETECT_THRESHOLD_3_17, GianiDefaultParams.BLOB_CHAN_DETECT_THRESHOLD);
        map.put(DeprecatedProps.BLOB_CHAN_SEG_THRESH_METHOD_3_17, GianiDefaultParams.BLOB_CHAN_SEG_THRESH_METHOD);
        return map;
    }

    protected static void mapControlChanges(Properties props) {
        if (props.getProperty(GianiDefaultParams.NUC_MAXIMA_DETECT_BLOBS) != null && Boolean.parseBoolean(props.getProperty(GianiDefaultParams.NUC_MAXIMA_DETECT_BLOBS))) {
            props.setProperty(GianiDefaultParams.NUC_CENTROID_LOCALISATION_METHOD, GianiDefaultParams.NUC_MAXIMA_DETECT_BLOBS);
        } else if (props.getProperty(GianiDefaultParams.NUC_MAXIMA_DETECT_HESSIAN) != null &&Boolean.parseBoolean(props.getProperty(GianiDefaultParams.NUC_MAXIMA_DETECT_HESSIAN))) {
            props.setProperty(GianiDefaultParams.NUC_CENTROID_LOCALISATION_METHOD, GianiDefaultParams.NUC_MAXIMA_DETECT_HESSIAN);
        }
    }
}

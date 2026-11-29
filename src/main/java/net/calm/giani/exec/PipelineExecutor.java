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
package net.calm.giani.exec;

import ij.IJ;
import ij.measure.ResultsTable;
import ij.plugin.filter.Analyzer;
import ij.plugin.frame.RoiManager;
import loci.common.DebugTools;
import loci.formats.FormatException;
import mcib3d.geom.Objects3DPopulation;
import net.calm.giani.gianiparams.GianiDefaultParams;
import net.calm.iaclasslibrary.IO.BioFormats.BioFormatsFileLister;
import net.calm.iaclasslibrary.IO.BioFormats.BioFormatsImg;
import net.calm.iaclasslibrary.IO.DataReader;
import net.calm.iaclasslibrary.IO.DataWriter;
import net.calm.iaclasslibrary.IO.PropertyWriter;
import net.calm.iaclasslibrary.Process.MultiThreadedProcess;
import net.calm.iaclasslibrary.Process.ProcessPipeline;
import net.calm.iaclasslibrary.TimeAndDate.TimeAndDate;
import net.calm.iaclasslibrary.UtilClasses.GenUtils;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.io.FilenameUtils;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.regex.Pattern;

/**
 * Runs a GIANI {@link ProcessPipeline}
 *
 * @author Dave Barry
 * @since 1.0.0
 */
public class PipelineExecutor extends Thread {

    private final ProcessPipeline pipeline;
    private final Properties props;
    private final Objects3DPopulation cells;
    private final List<CellLineageTracker.CellTrack> lineageTracks = new ArrayList<>();
    private final Map<String, Integer> trackIdByCell = new HashMap<>();
    // Written by this thread, read by the caller after join(), which
    // guarantees visibility.
    private boolean csvOutputsSaved = false;

    /**
     * Construct an executor with the specified pipeline, properties, and the
     * shared cell population that the segmentation stage fills.
     * @param pipeline the {@link ProcessPipeline} to be executed
     * @param props the parameter-value pairs for every process in the pipeline
     * @param cells the {@link Objects3DPopulation} that stores the segmentations
     */
    public PipelineExecutor(ProcessPipeline pipeline, Properties props, Objects3DPopulation cells) {
        this.pipeline = pipeline;
        this.props = props;
        this.cells = cells;
    }

    /**
     * Execute the pipeline
     */
    public void run() {
        DebugTools.setRootLevel("WARN");
        IJ.log(String.format("Start %s", TimeAndDate.getCurrentTimeAndDate()));
        IJ.log(String.format("Number of Processors: %s", Runtime.getRuntime().availableProcessors()));
        IJ.log(String.format("%s %s", GianiDefaultParams.TITLE, TimeAndDate.getCurrentTimeAndDate()));
        RoiManager rm = RoiManager.getInstance();
        if (rm != null) {
            rm.reset();
        }
        ResultsTable rt = ResultsTable.getResultsTable();
        if (rt != null) {
            rt.reset();
        }
        File input = new File(props.getProperty(GianiDefaultParams.INPUT_DIR_LABEL));
        IJ.log(String.format("Input: %s", input.getAbsolutePath()));
        File outputDir = new File(props.getProperty(GianiDefaultParams.OUTPUT_DIR_LABEL));
        IJ.log(String.format("Output: %s", outputDir.getAbsolutePath()));
        ArrayList<String> files;
        if (input.isDirectory()) {
            files = BioFormatsFileLister.obtainValidFileList(input);
        } else {
            files = new ArrayList<>();
            files.add(input.getName());
            input = new File(input.getParent());
        }
        ExecutorService exec = Executors.newSingleThreadExecutor();
        boolean processAllTimepoints = Boolean.parseBoolean(props.getProperty(GianiDefaultParams.PROCESS_ALL_TIMEPOINTS));
        boolean trackLineage = Boolean.parseBoolean(props.getProperty(GianiDefaultParams.TRACK_LINEAGE));
        int timeSelect = -1;
        try {
            timeSelect = Integer.parseInt(props.getProperty(GianiDefaultParams.TIME_SELECT));
        } catch (NumberFormatException e) {
            IJ.log("Specific timepoint not a parsable integer - ignoring.");
        }
        double linkingDistance = -1;
        try {
            linkingDistance = Double.parseDouble(props.getProperty(GianiDefaultParams.TRACK_LINKING_DISTANCE));
        } catch (NumberFormatException e) {
            IJ.log("Linking distance not a parsable number - deriving from nucleus size.");
        }
        int maxFrameGap = 2;
        try {
            maxFrameGap = Integer.parseInt(props.getProperty(GianiDefaultParams.TRACK_MAX_FRAME_GAP));
        } catch (NumberFormatException e) {
            IJ.log("Max frame gap not a parsable integer - using default.");
        }
        while (files.size() > 0) {
            String file = files.get(0);
            try (BioFormatsImg img = new BioFormatsImg()) {
                try {
                    img.setId(String.format("%s%s%s", input, File.separator, file));
                } catch (IOException | FormatException e) {
                    // An uninitialised reader cannot report its related files, so
                    // drop just this file and carry on with the rest of the batch.
                    GenUtils.logError(e, String.format("Failed to initialise %s - skipping.", file));
                    files.remove(0);
                    continue;
                }
                props.put(img.reformatFileName(), file);
                IJ.log(String.format("Analysing file %s", FilenameUtils.getName(file)));
                int nSeries = img.getSeriesCount();
                int s0 = 0;
                try {
                    int specificSeries = Integer.parseInt(props.getProperty(GianiDefaultParams.SPECIFIC_SERIES));
                    if (specificSeries > -1 && specificSeries < nSeries) {
                        s0 = specificSeries;
                        nSeries = specificSeries + 1;
                    }
                } catch (NumberFormatException e) {
                    IJ.log("Specific series not a parsable integer - ignoring.");
                }
                for (int s = s0; s < nSeries; s++) {
                    IJ.log(String.format("Analysing series %d", s));
                    if (img.getSizeZ(s) < 2) {
                        IJ.log("Only 2 dimensions - skipping.");
                        continue;
                    }
                    props.setProperty(GianiDefaultParams.SERIES_SELECT_LABEL, String.valueOf(s));
                    props.setProperty(GianiDefaultParams.UNITS, img.getUnits(s));
                    CellLineageTracker lineageTracker = trackLineage ? new CellLineageTracker(linkingDistance, maxFrameGap) : null;
                    int[] tRange = timeRange(img.getSizeT(s), timeSelect, processAllTimepoints);
                    for (int t = tRange[0]; t < tRange[1]; t++) {
                        IJ.log(String.format("Analysing timepoint %d", t));
                        for (MultiThreadedProcess process : pipeline) {
                            if (process != null) {
                                IJ.log(String.format("%s Process %s", TimeAndDate.getCurrentTimeAndDate(), process.getClass().toString()));
                                try {
                                    process.setTime(t);
                                    process.setup(img, props, process.getPropLabels());
                                    Future f = exec.submit(process, img);
                                    f.get();
                                } catch (InterruptedException | ExecutionException e) {
                                    GenUtils.logError(e, String.format("Failed to execute process %s", process.getClass().toString()));
                                }
                            }
                        }
                        if (lineageTracker != null) {
                            lineageTracker.addTimepoint(t, cells);
                        }
                    }
                    if (lineageTracker != null) {
                        List<CellLineageTracker.CellTrack> tracks = lineageTracker.track();
                        lineageTracks.addAll(tracks);
                        for (CellLineageTracker.CellTrack track : tracks) {
                            trackIdByCell.put(trackKey(s, track.time(), track.label()), track.trackId() + CellLineageTracker.TRACK_LABEL_OFFSET);
                        }
                        IJ.log(String.format("Tracked %d cell observations across %d lineages", tracks.size(),
                                tracks.stream().map(CellLineageTracker.CellTrack::trackId).distinct().count()));
                    }
                }
                updateFileList(img, files);
            } catch (IOException e) {
                GenUtils.logError(e, String.format("Failed to close image reader for %s", file));
            }
        }
        exec.shutdown();
        if (!trackIdByCell.isEmpty()) {
            annotateTrackIds(Analyzer.getResultsTable(), trackIdByCell);
        }
        // The remaining outputs are still attempted if a CSV fails, so whatever
        // can be saved is available for diagnosis; the run is reported as
        // failed afterwards (see csvOutputsSaved).
        csvOutputsSaved = saveCsvOutputs(outputDir, Analyzer.getResultsTable(), lineageTracks);
        try {
            TrackMaskWriter.write(outputDir, lineageTracks);
        } catch (IOException e) {
            GenUtils.logError(e, "Failed to write track-labelled masks.");
        }
        try {
            annotateSpotSummary(outputDir, trackIdByCell);
        } catch (IOException e) {
            GenUtils.logError(e, "Failed to annotate spot summary CSV.");
        }
        try {
            PropertyWriter.saveProperties(props, outputDir.getAbsolutePath(), GianiDefaultParams.TITLE, true);
        } catch (Exception e) {
            GenUtils.logError(e, "Failed to save property file.");
        }
        if (csvOutputsSaved) {
            IJ.log(String.format("Done %s", TimeAndDate.getCurrentTimeAndDate()));
        } else {
            IJ.log(String.format("FAILED %s: one or more results CSV files could not be saved (see errors above).",
                    TimeAndDate.getCurrentTimeAndDate()));
        }
    }

    /**
     * @return {@code false} if the results CSV, the spots CSV when spot
     * localisation produced spot rows, or the tracks CSV when tracking
     * produced any tracks, could not be saved. Those are the run's primary
     * outputs, so the headless CLI exits non-zero when this is {@code false}
     * (otherwise a job that wrote no CSV, e.g. on a full disk or exceeded
     * quota, would look successful to a batch scheduler). Masks,
     * {@code properties.xml} and the spot-summary annotation are secondary:
     * a failure there is logged but does not fail the run. Only meaningful
     * once the thread has finished.
     */
    public boolean csvOutputsSaved() {
        return csvOutputsSaved;
    }

    /**
     * Saves the results CSV, the spots CSV when spot localisation produced any
     * spot rows, and the tracks CSV when there are lineage tracks. All are
     * attempted even if an earlier one fails.
     * <p>
     * Spot rows are split out of the results table into their own CSV (3.18.1):
     * in a spot run they are most of the rows, and they carry spot-only columns
     * that are meaningless for nucleus, cell and cytoplasm rows. The spots CSV
     * counts as a primary output like the results CSV, because those rows used
     * to be part of it.
     *
     * @return {@code true} only if every CSV that should be written was written
     */
    static boolean saveCsvOutputs(File outputDir, ResultsTable results, List<CellLineageTracker.CellTrack> tracks) {
        boolean saved = true;
        ResultsTable[] split = splitSpotRows(results);
        ResultsTable objects = split[0];
        ResultsTable spots = split[1];
        File resultsCsv = new File(outputDir, String.format("%s_Output.csv", GianiDefaultParams.TITLE));
        try {
            DataWriter.saveResultsTable(objects, resultsCsv, false, true);
        } catch (IOException e) {
            GenUtils.logError(e, String.format("Results could NOT be saved to %s.", resultsCsv.getAbsolutePath()));
            saved = false;
        }
        if (spots.getCounter() > 0) {
            File spotsCsv = new File(outputDir, String.format("%s_Spots.csv", GianiDefaultParams.TITLE));
            try {
                DataWriter.saveResultsTable(spots, spotsCsv, false, true);
            } catch (IOException e) {
                GenUtils.logError(e, String.format("Spot results could NOT be saved to %s.", spotsCsv.getAbsolutePath()));
                saved = false;
            }
        }
        try {
            UltrackCsvWriter.write(outputDir, tracks);
        } catch (IOException e) {
            GenUtils.logError(e, String.format("Lineage tracks could NOT be saved to %s.",
                    new File(outputDir, "GIANI_tracks.csv").getAbsolutePath()));
            saved = false;
        }
        return saved;
    }

    /**
     * Object type in a results-table label, e.g.
     * {@code image.ome.tiff-S0_Spot_T4_Channel_0_12}: the series index then the
     * type. Matched on the {@code -S<n>_Spot_} segment rather than a bare
     * {@code "_Spot_"} so a file name containing that word is not misread.
     */
    static final Pattern SPOT_LABEL = Pattern.compile("-S\\d+_Spot_");

    /**
     * Columns IAClassLibrary adds only for spot rows (zero on every other row).
     * Removed from the nucleus/cell/cytoplasm table when spots are split out.
     */
    static final List<String> SPOT_ONLY_COLUMNS = List.of("Nuclear", "Channel");

    static boolean isSpotRow(ResultsTable rt, int row) {
        String label = rt.getLabel(row);
        if (label == null && rt.columnExists("Label")) {
            label = rt.getStringValue("Label", row);
        }
        return label != null && SPOT_LABEL.matcher(label).find();
    }

    /**
     * Splits a results table into its nucleus/cell/cytoplasm rows and its spot
     * rows, preserving row order and every value (including any
     * {@code Track ID}). The input is not modified.
     *
     * @return {@code [objects, spots]}; {@code spots} is empty when there are no
     * spot rows, in which case {@code objects} is an unchanged copy
     */
    static ResultsTable[] splitSpotRows(ResultsTable results) {
        ResultsTable objects = (ResultsTable) results.clone();
        ResultsTable spots = (ResultsTable) results.clone();
        boolean anySpots = false;
        for (int row = results.getCounter() - 1; row >= 0; row--) {
            if (isSpotRow(results, row)) {
                objects.deleteRow(row);
                anySpots = true;
            } else {
                spots.deleteRow(row);
            }
        }
        if (anySpots) {
            for (String column : SPOT_ONLY_COLUMNS) {
                if (objects.columnExists(column)) {
                    objects.deleteColumn(column);
                }
            }
        }
        return new ResultsTable[]{objects, spots};
    }

    private void updateFileList(BioFormatsImg img, ArrayList<String> files) {
        String[] relatedFiles = img.getFileList();
        for (String rf : relatedFiles) {
            for (String f : files) {
                if (f.equalsIgnoreCase(FilenameUtils.getName(rf))) {
                    files.remove(f);
                    break;
                }
            }
        }
    }

    /**
     * Resolves the inclusive-start / exclusive-end timepoint range for a series.
     * A valid specific timepoint wins; otherwise timelapse mode spans all frames;
     * otherwise a single frame ({@code t = 0}) is processed.
     */
    static int[] timeRange(int nTime, int timeSelect, boolean processAllTimepoints) {
        if (timeSelect >= 0 && timeSelect < nTime) {
            return new int[]{timeSelect, timeSelect + 1};
        }
        if (processAllTimepoints && nTime > 0) {
            return new int[]{0, nTime};
        }
        return new int[]{0, 1};
    }

    static String trackKey(int series, int time, int cellLabel) {
        return series + ":" + time + ":" + cellLabel;
    }

    static void annotateTrackIds(ResultsTable rt, Map<String, Integer> trackIdByCell) {
        for (int row = 0; row < rt.getCounter(); row++) {
            int series = (int) rt.getValue("Series", row);
            int time = (int) rt.getValue("Time", row);
            int cellLabel = (int) rt.getValue("Cell_Index", row);
            rt.setValue("Track ID", row, trackIdByCell.getOrDefault(trackKey(series, time, cellLabel), 0));
        }
    }

    /**
     * Adds a {@code Track ID} column to the per-cell spot summary CSV written by
     * IAClassLibrary's colocalise stage, mapping each row's
     * {@code (series, time, cellIndex)} to its lineage track id.
     */
    static void annotateSpotSummary(File outputDir, Map<String, Integer> trackIdByCell) throws IOException {
        File csv = new File(outputDir, "spot_summary_data.csv");
        if (!csv.isFile() || trackIdByCell.isEmpty()) {
            return;
        }
        ArrayList<String> colHeadings = new ArrayList<>();
        double[][] data = DataReader.readCSVFile(csv, CSVFormat.EXCEL, colHeadings, null);
        int nRows = data.length;
        int cellIndexCol = colHeadings.indexOf("Cell_Index");
        int timeCol = colHeadings.indexOf("Time");
        int seriesCol = colHeadings.indexOf("Series");
        if (nRows == 0 || cellIndexCol < 0 || timeCol < 0 || seriesCol < 0) {
            return;
        }
        int nCols = colHeadings.size();
        double[][] annotated = new double[nRows][nCols + 1];
        for (int r = 0; r < nRows; r++) {
            System.arraycopy(data[r], 0, annotated[r], 0, nCols);
            int series = (int) data[r][seriesCol];
            int time = (int) data[r][timeCol];
            int cellLabel = (int) data[r][cellIndexCol];
            annotated[r][nCols] = trackIdByCell.getOrDefault(trackKey(series, time, cellLabel), 0);
        }
        String[] headings = new String[nCols + 1];
        for (int c = 0; c < nCols; c++) {
            headings[c] = colHeadings.get(c);
        }
        headings[nCols] = "Track ID";
        DataWriter.saveValues(annotated, csv, headings, null, false);
    }

}

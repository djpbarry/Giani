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
package net.calm.giani.exec;

import ij.measure.ResultsTable;
import net.calm.giani.gianiparams.GianiDefaultParams;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Spot rows are split out of the results table into their own CSV (3.18.1).
 * In the CHO test run they were 3,455 of 3,686 rows of the main CSV and added
 * spot-only {@code Nuclear} / {@code Channel} columns to every row. The labels
 * below follow the shape IAClassLibrary writes
 * ({@code <image>-S<series>_<Type>_T<t>[_Channel_<c>]_<index>}).
 */
class PipelineExecutorSpotSplitTest {

    private static final String IMAGE = "Fluo.N3DH.CHO.ome.tiff";

    private static void addRow(ResultsTable rt, String label, int cellIndex, double nuclear, double channel, int trackId) {
        rt.incrementCounter();
        int row = rt.getCounter() - 1;
        rt.setLabel(label, row);
        rt.setValue("Cell_Index", row, cellIndex);
        rt.setValue("Time", row, 0);
        rt.setValue("Series", row, 0);
        rt.setValue("Nuclear", row, nuclear);
        rt.setValue("Channel", row, channel);
        rt.setValue("Track ID", row, trackId);
    }

    /** Nucleus, cell and cytoplasm rows for cell 1, then two spots in it, then cell 2's nucleus. */
    private static ResultsTable mixedTable() {
        ResultsTable rt = new ResultsTable();
        addRow(rt, IMAGE + "-S0_Nucleus_T0_1", 1, 0, 0, 7);
        addRow(rt, IMAGE + "-S0_Cell_1", 1, 0, 0, 7);
        addRow(rt, IMAGE + "-S0_Cytoplasm_T0_1", 1, 0, 0, 7);
        addRow(rt, IMAGE + "-S0_Spot_T0_Channel_0_1", 1, 1, 0, 7);
        addRow(rt, IMAGE + "-S0_Spot_T0_Channel_0_2", 1, 0, 0, 7);
        addRow(rt, IMAGE + "-S0_Nucleus_T0_2", 2, 0, 0, 8);
        return rt;
    }

    private static ResultsTable objectsOnlyTable() {
        ResultsTable rt = new ResultsTable();
        rt.incrementCounter();
        rt.setLabel(IMAGE + "-S0_Nucleus_T0_1", 0);
        rt.setValue("Cell_Index", 0, 1);
        rt.setValue("Time", 0, 0);
        rt.setValue("Series", 0, 0);
        return rt;
    }

    private static String csv(String suffix) {
        return GianiDefaultParams.TITLE + suffix;
    }

    @Test
    void splitsSpotRowsFromObjectRowsInOrder() {
        ResultsTable[] split = PipelineExecutor.splitSpotRows(mixedTable());
        ResultsTable objects = split[0];
        ResultsTable spots = split[1];

        assertEquals(4, objects.getCounter());
        assertEquals(IMAGE + "-S0_Nucleus_T0_1", objects.getLabel(0));
        assertEquals(IMAGE + "-S0_Cell_1", objects.getLabel(1));
        assertEquals(IMAGE + "-S0_Cytoplasm_T0_1", objects.getLabel(2));
        assertEquals(IMAGE + "-S0_Nucleus_T0_2", objects.getLabel(3));

        assertEquals(2, spots.getCounter());
        assertEquals(IMAGE + "-S0_Spot_T0_Channel_0_1", spots.getLabel(0));
        assertEquals(IMAGE + "-S0_Spot_T0_Channel_0_2", spots.getLabel(1));
    }

    @Test
    void objectTableLosesSpotOnlyColumnsAndSpotTableKeepsEverything() {
        ResultsTable[] split = PipelineExecutor.splitSpotRows(mixedTable());
        ResultsTable objects = split[0];
        ResultsTable spots = split[1];

        assertFalse(objects.columnExists("Nuclear"));
        assertFalse(objects.columnExists("Channel"));
        assertTrue(objects.columnExists("Track ID"));
        assertEquals(8.0, objects.getValue("Track ID", 3));

        assertEquals(1.0, spots.getValue("Nuclear", 0));
        assertEquals(0.0, spots.getValue("Nuclear", 1));
        assertEquals(1.0, spots.getValue("Cell_Index", 1));
        assertEquals(7.0, spots.getValue("Track ID", 0), "spot rows keep their cell's Track ID");
    }

    @Test
    void inputTableIsNotModified() {
        ResultsTable input = mixedTable();
        PipelineExecutor.splitSpotRows(input);

        assertEquals(6, input.getCounter());
        assertTrue(input.columnExists("Nuclear"));
    }

    @Test
    void tableWithoutSpotsIsLeftWhole() {
        ResultsTable[] split = PipelineExecutor.splitSpotRows(objectsOnlyTable());

        assertEquals(1, split[0].getCounter());
        assertEquals(0, split[1].getCounter());
    }

    /** Only the object-type segment after {@code -S<n>_} counts, not the word anywhere in the label. */
    @Test
    void fileNameContainingSpotIsNotMistakenForASpotRow() {
        ResultsTable rt = new ResultsTable();
        rt.incrementCounter();
        rt.setLabel("my_Spot_assay.tif-S0_Nucleus_T0_1", 0);

        assertFalse(PipelineExecutor.isSpotRow(rt, 0));
    }

    @Test
    void writesSeparateResultsAndSpotsCsvs(@TempDir Path out) throws Exception {
        boolean saved = PipelineExecutor.saveCsvOutputs(out.toFile(), mixedTable(), List.of());

        assertTrue(saved);
        String results = Files.readString(out.resolve(csv("_Output.csv")), StandardCharsets.ISO_8859_1);
        String spots = Files.readString(out.resolve(csv("_Spots.csv")), StandardCharsets.ISO_8859_1);
        assertFalse(results.contains("_Spot_"), "no spot rows in the results CSV");
        assertFalse(results.contains("Nuclear"), "no spot-only columns in the results CSV");
        assertTrue(results.contains("_Cytoplasm_T0_1"));
        assertTrue(spots.contains("_Spot_T0_Channel_0_2"));
        assertTrue(spots.contains("Nuclear"));
        assertFalse(spots.contains("_Nucleus_"), "no object rows in the spots CSV");
    }

    @Test
    void writesNoSpotsCsvWhenThereAreNoSpots(@TempDir Path out) {
        boolean saved = PipelineExecutor.saveCsvOutputs(out.toFile(), objectsOnlyTable(), List.of());

        assertTrue(saved);
        assertTrue(Files.notExists(out.resolve(csv("_Spots.csv"))));
        assertTrue(out.resolve(csv("_Output.csv")).toFile().length() > 0);
    }

    /** The spot rows used to be part of the results CSV, so losing them still fails the run. */
    @Test
    void failsWhenTheSpotsCsvCannotBeSavedButStillWritesTheResultsCsv(@TempDir Path out) throws Exception {
        Files.createDirectory(out.resolve(csv("_Spots.csv")));

        boolean saved = PipelineExecutor.saveCsvOutputs(out.toFile(), mixedTable(), List.of());

        assertFalse(saved, "an unsaved spots CSV must fail the run");
        assertTrue(out.resolve(csv("_Output.csv")).toFile().length() > 0,
                "the results CSV should still be written when only the spots CSV fails");
    }
}

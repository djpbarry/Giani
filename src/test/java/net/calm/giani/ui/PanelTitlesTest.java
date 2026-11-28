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
package net.calm.giani.ui;

import net.calm.giani.exec.PipelineBuilder;
import net.calm.giani.gianiparams.GianiDefaultParams;
import net.calm.iaclasslibrary.IO.BioFormats.BioFormatsImg;
import net.calm.iaclasslibrary.UIClasses.LayerPanel;
import org.junit.jupiter.api.Test;

import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import java.awt.Component;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Step 3b: the Select Input, Tracking, Measurement and final panels used to have
 * no heading, while the other panels show a bold one. A title is display only, so
 * it must not be a parameter: {@code PropertyExtractor} would treat the text of any
 * label that {@code setLabelFor}s a control as a key.
 */
class PanelTitlesTest {

    private static final String[] CHANNEL_LABELS = {
            GianiDefaultParams.INPUT_DIR_LABEL,
            GianiDefaultParams.INPUT_FILE_LABEL,
            GianiDefaultParams.SERIES_SELECT_LABEL,
            GianiDefaultParams.PREVIEW_CHAN_SELECT_LABEL};

    private record Titled(String title, JPanel panel) {
    }

    private static List<Titled> titledPanels(Properties props) {
        BioFormatsImg img = new BioFormatsImg();
        List<Titled> panels = new ArrayList<>();
        panels.add(new Titled(GianiDefaultParams.SELECT_INPUT_TITLE,
                new SelectInputPanel(props, img, CHANNEL_LABELS, null)));
        panels.add(new Titled(GianiDefaultParams.TRACKING_TITLE, new TrackingPanel(props, img)));
        panels.add(new Titled(GianiDefaultParams.MEASURE_TITLE,
                new MeasurementPanel(props, img, null, PipelineBuilder.getMeasurePropLabels(), null)));
        panels.add(new Titled(GianiDefaultParams.RUN_TITLE, new LocalisationPanel()));
        return panels;
    }

    private static JLabel titleLabel(JPanel panel, String title) {
        for (Component c : panel.getComponents()) {
            if (c instanceof JLabel label && title.equals(label.getText())) {
                return label;
            }
        }
        return null;
    }

    private static GridBagConstraints constraints(JPanel panel, Component c) {
        return ((GridBagLayout) panel.getLayout()).getConstraints(c);
    }

    @Test
    void theTitlesAreAsAgreed() {
        assertEquals("Select Input", GianiDefaultParams.SELECT_INPUT_TITLE);
        assertEquals("Timelapse and Tracking", GianiDefaultParams.TRACKING_TITLE);
        assertEquals("Measure", GianiDefaultParams.MEASURE_TITLE);
        assertEquals("Ready to Run", GianiDefaultParams.RUN_TITLE);
        // Reworded so the wizard reads consistently: "Detect" matches the
        // parameter labels inside the panels, and "Nuclear Centres" separates
        // finding one seed per nucleus from segmenting it.
        assertEquals("Detect Nuclear Centres", GianiDefaultParams.NUC_CENTROID_LOCALISATION_TITLE);
        assertEquals("Remove Background in Nuclear Channel", GianiDefaultParams.NUC_TOP_HAT_TITLE);
        assertEquals("Detect Spots in Channel ", GianiDefaultParams.FOCI_CENTROID_LOCALISATION_TITLE);
        assertEquals("Smooth Nuclear Channel", GianiDefaultParams.NUC_GAUSS_FILTER_TITLE);
        assertEquals("Segment Nuclei", GianiDefaultParams.NUC_SEG_TITLE);
        assertEquals("Smooth Cell Channel", GianiDefaultParams.CELL_GAUSS_FILTER_TITLE);
        assertEquals("Segment Cells", GianiDefaultParams.CELL_SEG_TITLE);
    }

    @Test
    void everyTitleIsDistinctAndNeverBlank() {
        List<String> titles = List.of(
                GianiDefaultParams.SELECT_INPUT_TITLE, GianiDefaultParams.TRACKING_TITLE,
                GianiDefaultParams.NUC_CENTROID_LOCALISATION_TITLE, GianiDefaultParams.NUC_GAUSS_FILTER_TITLE,
                GianiDefaultParams.NUC_TOP_HAT_TITLE, GianiDefaultParams.NUC_SEG_TITLE,
                GianiDefaultParams.CELL_GAUSS_FILTER_TITLE, GianiDefaultParams.CELL_SEG_TITLE,
                GianiDefaultParams.MEASURE_TITLE, GianiDefaultParams.FOCI_CENTROID_LOCALISATION_TITLE,
                GianiDefaultParams.RUN_TITLE);
        Set<String> seen = new HashSet<>();
        for (String title : titles) {
            assertFalse(title == null || title.isBlank());
            assertTrue(seen.add(title), "duplicate title: " + title);
        }
    }

    @Test
    void eachPanelShowsItsTitleInTheHeadingStyleOfTheOthers() {
        for (Titled t : titledPanels(new GianiDefaultParams())) {
            String name = t.panel().getClass().getSimpleName();
            JLabel label = titleLabel(t.panel(), t.title());
            assertNotNull(label, name + " has no title '" + t.title() + "'");
            assertEquals(GianiDefaultParams.TITLE_FONT, label.getFont(), name);
            assertEquals(SwingConstants.CENTER, label.getHorizontalAlignment(), name);
            assertNull(label.getLabelFor(), name + ": a title must not label a control, or it becomes a key");
        }
    }

    @Test
    void theTitleIsTheTopRowAndAloneInIt() {
        for (Titled t : titledPanels(new GianiDefaultParams())) {
            String name = t.panel().getClass().getSimpleName();
            JLabel label = titleLabel(t.panel(), t.title());
            assertNotNull(label, name);
            GridBagConstraints title = constraints(t.panel(), label);
            assertEquals(0, title.gridy, name);
            assertEquals(GridBagConstraints.REMAINDER, title.gridwidth, name + ": the title spans every column");
            for (Component c : t.panel().getComponents()) {
                if (c != label) {
                    assertTrue(constraints(t.panel(), c).gridy >= 1,
                            name + ": " + c.getClass().getSimpleName() + " shares or precedes the title row");
                }
            }
        }
    }

    @Test
    void existingRowsKeepTheirOrderBelowTheTitle() {
        // Shifting must move every row by the same amount, not reshuffle them:
        // the channel list sits under its label, the buttons under the toggle.
        MeasurementPanel panel = new MeasurementPanel(new GianiDefaultParams(), new BioFormatsImg(), null,
                PipelineBuilder.getMeasurePropLabels(), null);
        int labelRow = -1, listRow = -1, toggleRow = -1, previewRow = -1;
        for (Component c : panel.getComponents()) {
            int row = constraints(panel, c).gridy;
            if (c instanceof JLabel l && l.getLabelFor() != null) {
                labelRow = row;
            } else if (c instanceof javax.swing.JScrollPane) {
                listRow = row;
            } else if (c instanceof javax.swing.JToggleButton) {
                toggleRow = row;
            } else if (c instanceof javax.swing.JButton b && "Preview Measurements".equals(b.getText())) {
                previewRow = row;
            }
        }
        assertEquals(1, labelRow);
        assertEquals(2, listRow);
        assertEquals(3, toggleRow);
        assertEquals(4, previewRow);
    }

    @Test
    void aTitleIsNeverCollectedAsAParameter() {
        Properties defaults = new GianiDefaultParams();
        List<Titled> panels = titledPanels(defaults);
        Properties collected = new Properties();
        for (Titled t : panels) {
            // The collection call wizard navigation uses (GIANIUI.navigate); it does
            // not build a preview pipeline, which these headless panels cannot.
            ((LayerPanel) t.panel()).setProperties(collected, t.panel());
        }
        assertFalse(collected.isEmpty(), "the collect should have harvested the panels' real parameters");

        for (Titled t : panels) {
            for (Map.Entry<Object, Object> entry : collected.entrySet()) {
                assertNotEquals(t.title(), entry.getKey(), "the title became a parameter key");
                assertNotEquals(t.title(), entry.getValue(), "the title became a parameter value");
            }
        }
    }
}

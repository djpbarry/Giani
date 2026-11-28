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

import net.calm.giani.gianiparams.GianiDefaultParams;
import net.calm.iaclasslibrary.IO.BioFormats.BioFormatsImg;
import org.junit.jupiter.api.Test;

import javax.swing.JComboBox;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import java.lang.reflect.Field;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Found in the 3.16.4 live test: on the Tracking panel most controls stayed
 * greyed out after choosing "All timepoints". Opening the panel in the default
 * "First timepoint only" mode forced the Track Lineage toggle off, and nothing
 * remembered that the user (or the shipped default) wanted it on, so choosing
 * "All timepoints" re-enabled the toggle but left it unticked, and the linking
 * controls depend on it. Ticking it by hand did not help either: the toggle had
 * no listener, so the linking controls were never re-enabled.
 */
class TrackingPanelLineagePreferenceTest {

    private static final String LINEAGE = GianiDefaultParams.TRACK_LINEAGE;
    private static final String PROCESS_ALL = GianiDefaultParams.PROCESS_ALL_TIMEPOINTS;

    @SuppressWarnings("unchecked")
    private static <T> T control(TrackingPanel panel, String name) throws Exception {
        Field field = TrackingPanel.class.getDeclaredField(name);
        field.setAccessible(true);
        return (T) field.get(panel);
    }

    private static TrackingPanel panelFor(Properties props) {
        TrackingPanel panel = new TrackingPanel(props, new BioFormatsImg());
        new JPanel().add(panel);
        return panel;
    }

    private static void chooseMode(TrackingPanel panel, String mode) throws Exception {
        JComboBox<String> combo = control(panel, "timepointsModeCombo");
        combo.setSelectedItem(mode);
    }

    private static JToggleButton lineageToggle(TrackingPanel panel) throws Exception {
        return control(panel, "trackLineageToggleButton");
    }

    private static boolean linkingModeEnabled(TrackingPanel panel) throws Exception {
        JComboBox<String> combo = control(panel, "linkingModeCombo");
        return combo.isEnabled();
    }

    private static boolean maxMissingEnabled(TrackingPanel panel) throws Exception {
        JTextField field = control(panel, "maxMissingField");
        return field.isEnabled();
    }

    @Test
    void aFreshSessionTicksLineageOnceAllTimepointsIsChosen() throws Exception {
        TrackingPanel panel = panelFor(new GianiDefaultParams());
        JToggleButton toggle = lineageToggle(panel);
        assertFalse(toggle.isEnabled(), "first-timepoint mode cannot track");
        assertFalse(toggle.isSelected());

        chooseMode(panel, TrackingPanel.MODE_ALL);

        assertTrue(toggle.isEnabled());
        assertTrue(toggle.isSelected(), "the shipped default is Track Lineage = true");
    }

    @Test
    void choosingAllTimepointsEnablesTheLinkingControls() throws Exception {
        TrackingPanel panel = panelFor(new GianiDefaultParams());
        assertFalse(linkingModeEnabled(panel));
        assertFalse(maxMissingEnabled(panel));

        chooseMode(panel, TrackingPanel.MODE_ALL);

        assertTrue(linkingModeEnabled(panel));
        assertTrue(maxMissingEnabled(panel));
    }

    @Test
    void tickingTheToggleEnablesTheLinkingControls() throws Exception {
        Properties props = new GianiDefaultParams();
        props.setProperty(PROCESS_ALL, "true");
        props.setProperty(LINEAGE, "false");
        TrackingPanel panel = panelFor(props);
        JToggleButton toggle = lineageToggle(panel);
        assertFalse(toggle.isSelected(), "an explicit 'no' while all timepoints are analysed is respected");
        assertFalse(linkingModeEnabled(panel));

        toggle.doClick();

        assertTrue(toggle.isSelected());
        assertTrue(linkingModeEnabled(panel), "the toggle must refresh the controls that depend on it");
        assertTrue(maxMissingEnabled(panel));

        toggle.doClick();

        assertFalse(linkingModeEnabled(panel));
        assertFalse(maxMissingEnabled(panel));
    }

    @Test
    void anExplicitNoSurvivesChangingModeAndComingBack() throws Exception {
        Properties props = new GianiDefaultParams();
        TrackingPanel panel = panelFor(props);
        chooseMode(panel, TrackingPanel.MODE_ALL);
        JToggleButton toggle = lineageToggle(panel);
        toggle.doClick();
        assertFalse(toggle.isSelected(), "precondition: the user unticked it");

        chooseMode(panel, TrackingPanel.MODE_FIRST);
        chooseMode(panel, TrackingPanel.MODE_ALL);

        assertFalse(toggle.isSelected(), "the user's choice must not be undone by a round trip");
    }

    @Test
    void storedLineageIsFalseWhileTheModeCannotTrackAndTrueOnceItCan() throws Exception {
        Properties props = new GianiDefaultParams();
        TrackingPanel panel = panelFor(props);

        panel.setVariables();
        assertEquals("false", props.getProperty(LINEAGE), "no tracking output is possible, so none is requested");

        chooseMode(panel, TrackingPanel.MODE_ALL);
        panel.setVariables();
        assertEquals("true", props.getProperty(LINEAGE));
        assertEquals("true", props.getProperty(PROCESS_ALL));
    }

    @Test
    void thePreferenceSurvivesLeavingAndReEnteringInAModeThatCannotTrack() throws Exception {
        // Leaving collects the effective value (false); update() then re-reads it.
        // That false is not a decision, so it must not wipe the preference.
        Properties props = new GianiDefaultParams();
        TrackingPanel panel = panelFor(props);
        panel.setVisible(true);

        panel.setVisible(false);
        panel.setVisible(true);
        panel.update();
        chooseMode(panel, TrackingPanel.MODE_ALL);

        assertTrue(lineageToggle(panel).isSelected());
        assertTrue(linkingModeEnabled(panel));
    }

    @Test
    void anExplicitNoSurvivesLeavingAndReEnteringThePanel() throws Exception {
        Properties props = new GianiDefaultParams();
        TrackingPanel panel = panelFor(props);
        panel.setVisible(true);
        chooseMode(panel, TrackingPanel.MODE_ALL);
        lineageToggle(panel).doClick();

        panel.setVisible(false);
        panel.setVisible(true);
        panel.update();

        assertFalse(lineageToggle(panel).isSelected());
        assertEquals("false", props.getProperty(LINEAGE));
        assertEquals("true", props.getProperty(PROCESS_ALL));
    }

    @Test
    void aTickSetInCodeIsCollectedToo() throws Exception {
        // PropertyExtractor and other callers set the toggle without a click.
        Properties props = new GianiDefaultParams();
        TrackingPanel panel = panelFor(props);
        chooseMode(panel, TrackingPanel.MODE_ALL);
        lineageToggle(panel).setSelected(false);

        panel.setVariables();

        assertEquals("false", props.getProperty(LINEAGE));
        assertFalse(lineageToggle(panel).isSelected());
    }

    @Test
    void lineageWantedTable() {
        // A stored 'true' is always a wish.
        assertTrue(TrackingPanel.lineageWantedFor("true", TrackingPanel.MODE_ALL, false));
        assertTrue(TrackingPanel.lineageWantedFor("true", TrackingPanel.MODE_FIRST, false));
        // A stored 'false' is a decision only where tracking is possible.
        assertFalse(TrackingPanel.lineageWantedFor("false", TrackingPanel.MODE_ALL, true));
        // Elsewhere it is just what the panel forced, so the current wish stands.
        assertTrue(TrackingPanel.lineageWantedFor("false", TrackingPanel.MODE_FIRST, true));
        assertFalse(TrackingPanel.lineageWantedFor("false", TrackingPanel.MODE_FIRST, false));
        assertTrue(TrackingPanel.lineageWantedFor("false", TrackingPanel.MODE_SINGLE, true));
        // Missing or odd values count as not stored.
        assertTrue(TrackingPanel.lineageWantedFor(null, TrackingPanel.MODE_FIRST, true));
        assertFalse(TrackingPanel.lineageWantedFor(null, TrackingPanel.MODE_ALL, true));
    }
}

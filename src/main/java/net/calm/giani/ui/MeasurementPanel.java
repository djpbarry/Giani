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
package net.calm.giani.ui;

import ij.plugin.filter.Analyzer;
import net.calm.giani.gianiparams.GIANIParamInfos;
import net.calm.giani.gianiparams.GianiDefaultParams;
import net.calm.iaclasslibrary.IO.BioFormats.BioFormatsImg;
import net.calm.iaclasslibrary.Process.MultiThreadedProcess;
import net.calm.iaclasslibrary.Process.ROI.MultiThreadedROIConstructor;
import net.calm.iaclasslibrary.UIClasses.LayerPanel;
import net.calm.iaclasslibrary.UIClasses.Updateable;

import javax.swing.*;
import java.net.URI;
import java.util.Properties;
import java.util.function.Supplier;

/**
 * Panel to specify which channels fluorescence intensities should be measured in the {@link GIANIUI}
 *
 * @author Dave Barry
 * @since 1.0.0
 */
public class MeasurementPanel extends LayerPanel implements Updateable {
    private final GIANIParamInfos info;
    private final Supplier<MultiThreadedProcess> processFactory;

    /**
     * Default constructor
     */
    public MeasurementPanel() {
        this(null, null, null, null, null);
    }

    /**
     * Constructs a MeasurementPanel and associates the specified Properties, BioFormatsImg and process with it.
     *
     * @param props contains the parameters governing how the process associated with this panel will run
     * @param img the image that the process associated with this panel will run on
     * @param processFactory supplies a fresh process for previews; the panel does not retain a shared pipeline process
     * @param propLabels the labels associated with the parameters that this panel will display
     * @param helpURI link to an online help page describing how to use this panel
     */
    public MeasurementPanel(Properties props, BioFormatsImg img, Supplier<MultiThreadedProcess> processFactory, String[] propLabels, URI helpURI) {
        super(props, img, null, propLabels, helpURI);
        this.processFactory = processFactory;
        this.info = new GIANIParamInfos();
        initComponents();
        setToolTips();
    }

    /**
     * Builds and lays out this component's Swing controls.
     */
    @SuppressWarnings("unchecked")
    private void initComponents() {
        java.awt.GridBagConstraints gridBagConstraints;

        measurePreviewButton = new javax.swing.JButton();
        channelScrollPane = new javax.swing.JScrollPane();
        channelList = new javax.swing.JList<>();
        channelSelectLabel = new javax.swing.JLabel();
        localiseSpotsToggleButton = new javax.swing.JToggleButton();
        helpButton = new javax.swing.JButton();

        setBorder(javax.swing.BorderFactory.createBevelBorder(javax.swing.border.BevelBorder.RAISED));
        setLayout(new java.awt.GridBagLayout());

        measurePreviewButton.setText("Preview Measurements");
        measurePreviewButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                measurePreviewButtonActionPerformed(evt);
            }
        });
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 3;
        gridBagConstraints.weightx = 1.0;
        gridBagConstraints.weighty = 1.0;
        gridBagConstraints.insets = new java.awt.Insets(10, 10, 10, 10);
        add(measurePreviewButton, gridBagConstraints);

        channelList.setModel(new javax.swing.AbstractListModel<String>() {
            String[] strings = {"Item 1", "Item 2", "Item 3", "Item 4", "Item 5"};

            public int getSize() {
                return strings.length;
            }

            public String getElementAt(int i) {
                return strings[i];
            }
        });
        channelList.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        channelList.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mouseClicked(java.awt.event.MouseEvent evt) {
                channelListMouseClicked(evt);
            }
        });
        channelScrollPane.setViewportView(channelList);

        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 1;
        gridBagConstraints.gridwidth = 2;
        gridBagConstraints.fill = java.awt.GridBagConstraints.HORIZONTAL;
        gridBagConstraints.weightx = 1.0;
        gridBagConstraints.weighty = 1.0;
        gridBagConstraints.insets = new java.awt.Insets(10, 10, 10, 10);
        add(channelScrollPane, gridBagConstraints);

        channelSelectLabel.setText(propLabels[MultiThreadedROIConstructor.CHANNELS_LABEL]);
        channelSelectLabel.setLabelFor(channelScrollPane);
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 0;
        gridBagConstraints.gridwidth = 2;
        gridBagConstraints.fill = java.awt.GridBagConstraints.HORIZONTAL;
        gridBagConstraints.weightx = 1.0;
        gridBagConstraints.weighty = 1.0;
        add(channelSelectLabel, gridBagConstraints);

        localiseSpotsToggleButton.setText(propLabels[MultiThreadedROIConstructor.LOCALISE_LABEL]);
        localiseSpotsToggleButton.setSelected(Boolean.parseBoolean(props.getProperty(propLabels[1])));
        localiseSpotsToggleButton.addMouseListener(new java.awt.event.MouseAdapter() {
            public void mouseClicked(java.awt.event.MouseEvent evt) {
                localiseSpotsToggleButtonMouseClicked(evt);
            }
        });
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 2;
        gridBagConstraints.gridwidth = 2;
        gridBagConstraints.weightx = 1.0;
        gridBagConstraints.weighty = 1.0;
        gridBagConstraints.insets = new java.awt.Insets(10, 10, 10, 10);
        add(localiseSpotsToggleButton, gridBagConstraints);

        helpButton.setText("Help");
        helpButton.addActionListener(new java.awt.event.ActionListener() {
            public void actionPerformed(java.awt.event.ActionEvent evt) {
                helpButtonActionPerformed(evt);
            }
        });
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 1;
        gridBagConstraints.gridy = 3;
        gridBagConstraints.weightx = 1.0;
        gridBagConstraints.weighty = 1.0;
        gridBagConstraints.insets = new java.awt.Insets(10, 10, 10, 10);
        add(helpButton, gridBagConstraints);

        PanelTitle.addTo(this, GianiDefaultParams.MEASURE_TITLE);
    }

    protected void setToolTips() {
        channelScrollPane.setToolTipText(info.getProperty(propLabels[MultiThreadedROIConstructor.CHANNELS_LABEL]));
        channelList.setToolTipText(info.getProperty(propLabels[MultiThreadedROIConstructor.CHANNELS_LABEL]));
        localiseSpotsToggleButton.setToolTipText(info.getProperty(propLabels[MultiThreadedROIConstructor.LOCALISE_LABEL]));
        measurePreviewButton.setToolTipText(info.getProperty(GianiDefaultParams.PREVIEW_MEASURE));
        helpButton.setToolTipText(info.getProperty(GianiDefaultParams.HELP));
    }

    private void measurePreviewButtonActionPerformed(java.awt.event.ActionEvent evt) {
        setVariables();
        var preview = process;
        new Thread(() -> {
            preview.start();
            try {
                preview.join();
            } catch (InterruptedException e) {
                return;
            }
            javax.swing.SwingUtilities.invokeLater(() -> Analyzer.getResultsTable().show("Measurements"));
        }).start();
    }

    private void channelListMouseClicked(java.awt.event.MouseEvent evt) {
        this.dispatchEvent(evt);
    }

    private void localiseSpotsToggleButtonMouseClicked(java.awt.event.MouseEvent evt) {
        channelListMouseClicked(evt);
    }

    private void helpButtonActionPerformed(java.awt.event.ActionEvent evt) {
        openHelpPage(GianiDefaultParams.HELP_ERROR_MESSAGE);
    }

    public void setupProcess() {
        process = processFactory.get();
        process.setup(img, props, propLabels);
    }

    public void update() {
        if (img.getId() == null) {
            return;
        }
        int channels = img.getSizeC(img.getCurrentSeries());
        DefaultListModel model = new DefaultListModel();
        for (int c = 0; c < channels; c++) {
            model.addElement(String.format("Channel %d", c));
        }
        channelList.setModel(model);
        String selectedChannels = props.getProperty(propLabels[MultiThreadedROIConstructor.CHANNELS_LABEL]);
        if (selectedChannels == null) {
            return;
        }
        int selection = Integer.parseInt(selectedChannels);
        int n = model.getSize();
        for (int i = 0; i < n; i++) {
            if ((selection & (int) Math.pow(2.0, i)) != 0) {
                channelList.addSelectionInterval(i, i);
            }
        }
    }

    private javax.swing.JList<String> channelList;
    private javax.swing.JScrollPane channelScrollPane;
    private javax.swing.JLabel channelSelectLabel;
    private javax.swing.JButton helpButton;
    private javax.swing.JToggleButton localiseSpotsToggleButton;
    private javax.swing.JButton measurePreviewButton;
}

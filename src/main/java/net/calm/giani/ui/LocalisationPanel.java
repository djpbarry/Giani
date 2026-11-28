/*
 * Copyright (C) 2019 David Barry <david.barry at crick dot ac dot uk>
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

import net.calm.iaclasslibrary.IO.BioFormats.BioFormatsImg;
import net.calm.iaclasslibrary.Process.MultiThreadedProcess;
import net.calm.iaclasslibrary.UIClasses.LayerPanel;

import java.util.Properties;
import java.util.function.Supplier;

/**
 * Colocalisation panel in the {@link GIANIUI}
 *
 * @author Dave Barry
 * @since 1.0.0
 */
public class LocalisationPanel extends LayerPanel {

    private final Supplier<MultiThreadedProcess> processFactory;

    /**
     * Default constructor
     */
    public LocalisationPanel() {
        this(null, null, null, null);
    }

    /**
     * Constructs a LocalisationPanel and associates the specified Properties, BioFormatsImg and process with it.
     *
     * @param props contains the parameters governing how the process associated with this panel will run
     * @param img the image that the process associated with this panel will run on
     * @param processFactory supplies a fresh process for previews; the panel does not retain a shared pipeline process
     * @param propLabels the labels associated with the parameters that this panel will display
     */
    public LocalisationPanel(Properties props, BioFormatsImg img, Supplier<MultiThreadedProcess> processFactory, String[] propLabels) {
        super(props, img, null, propLabels, null);
        this.processFactory = processFactory;
        initComponents();
    }

    public void setupProcess() {
        process = processFactory.get();
        process.setup(img, props, propLabels);
    }
    
    /**
     * Builds and lays out this component's Swing controls.
     */
    @SuppressWarnings("unchecked")
    private void initComponents() {
        java.awt.GridBagConstraints gridBagConstraints;

        jLabel1 = new javax.swing.JLabel();

        setLayout(new java.awt.GridBagLayout());

        jLabel1.setFont(new java.awt.Font("Tahoma", 1, 12)); // NOI18N
        jLabel1.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        jLabel1.setText("All parameters set - click Run!");
        gridBagConstraints = new java.awt.GridBagConstraints();
        gridBagConstraints.gridx = 0;
        gridBagConstraints.gridy = 0;
        gridBagConstraints.fill = java.awt.GridBagConstraints.BOTH;
        gridBagConstraints.anchor = java.awt.GridBagConstraints.NORTHWEST;
        gridBagConstraints.weightx = 1.0;
        gridBagConstraints.weighty = 1.0;
        add(jLabel1, gridBagConstraints);

        PanelTitle.addTo(this, net.calm.giani.gianiparams.GianiDefaultParams.RUN_TITLE);
    }

    protected void setToolTips() {}
    
    private javax.swing.JLabel jLabel1;
}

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

import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import java.awt.Component;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;

/**
 * Gives a wizard panel the bold heading that the pipeline-step panels already
 * show (the layout of their own title: centred, {@link GianiDefaultParams#TITLE_FONT},
 * spanning every column).
 *
 * <p>Those panels lay the title out as part of their grid. The panels that had no
 * heading use explicit row numbers throughout, so adding one means moving every
 * existing row down by one; doing that here, once, avoids renumbering dozens of
 * constraints by hand and getting one wrong.
 *
 * <p>The title is a plain {@link JLabel} that deliberately never calls
 * {@code setLabelFor}: {@code PropertyExtractor} treats the text of any label that
 * labels a control as a parameter key, and a heading is display text only.
 */
final class PanelTitle {

    private PanelTitle() {
    }

    /**
     * Adds {@code title} as the top row of {@code panel}, which must already be
     * fully built and use a {@link GridBagLayout} with explicit rows.
     *
     * @param panel the panel to head; every existing component moves down one row
     * @param title the heading text
     * @return the heading label
     */
    static JLabel addTo(JPanel panel, String title) {
        GridBagLayout layout = (GridBagLayout) panel.getLayout();
        for (Component component : panel.getComponents()) {
            GridBagConstraints constraints = layout.getConstraints(component);
            if (constraints.gridy >= 0) {
                constraints.gridy++;
                layout.setConstraints(component, constraints);
            }
        }

        JLabel label = new JLabel(title);
        label.setFont(GianiDefaultParams.TITLE_FONT);
        label.setHorizontalAlignment(SwingConstants.CENTER);
        GridBagConstraints constraints = new GridBagConstraints();
        constraints.gridx = 0;
        constraints.gridy = 0;
        constraints.gridwidth = GridBagConstraints.REMAINDER;
        constraints.fill = GridBagConstraints.BOTH;
        constraints.weightx = 1.0;
        constraints.weighty = 1.0;
        constraints.insets = new Insets(10, 10, 10, 10);
        panel.add(label, constraints);
        return label;
    }
}

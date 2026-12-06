package com.tripatrack.admin;

import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dialog;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;

public class IngredientDialog {

    // Deben coincidir con los nombres de la tabla fodmap_groups
    private static final String[] GROUPS = {"Fructans", "GOS", "Lactose", "Excess fructose", "Polyols"};

    // Devuelve true si el ingrediente se guardó
    public static boolean show(Component parent, ApiClient api, ApiClient.Ingredient ingredient) {
        JDialog dialog = new JDialog(SwingUtilities.getWindowAncestor(parent),
                "Editar: " + ingredient.name(), Dialog.ModalityType.APPLICATION_MODAL);

        JCheckBox classified = new JCheckBox("Clasificado (revisado con una fuente)", ingredient.classified());

        JCheckBox[] groupBoxes = new JCheckBox[GROUPS.length];
        for (int i = 0; i < GROUPS.length; i++) {
            groupBoxes[i] = new JCheckBox(GROUPS[i], ingredient.groups().contains(GROUPS[i]));
        }

        JTextField serving = new JTextField(ingredient.servingNote() == null ? "" : ingredient.servingNote(), 40);
        JTextField source = new JTextField(ingredient.source() == null ? "" : ingredient.source(), 40);

        JLabel message = new JLabel(" ");
        message.setForeground(Color.RED);

        boolean[] saved = {false};
        JButton save = new JButton("Guardar");
        JButton cancel = new JButton("Cancelar");
        cancel.addActionListener(e -> dialog.dispose());

        save.addActionListener(e -> {
            // Primera validación, en el panel. La API vuelve a validar igual.
            if (classified.isSelected() && source.getText().isBlank()) {
                message.setText("Si está clasificado, la fuente es obligatoria");
                return;
            }
            List<String> groups = new ArrayList<>();
            for (JCheckBox box : groupBoxes) {
                if (box.isSelected()) {
                    groups.add(box.getText());
                }
            }
            String servingText = serving.getText().isBlank() ? null : serving.getText().trim();
            String sourceText = source.getText().isBlank() ? null : source.getText().trim();

            save.setEnabled(false);
            message.setText("Guardando...");
            new SwingWorker<Void, Void>() {
                @Override
                protected Void doInBackground() throws Exception {
                    api.updateIngredient(ingredient.id(), classified.isSelected(), servingText, sourceText, groups);
                    return null;
                }

                @Override
                protected void done() {
                    try {
                        get();
                        saved[0] = true;
                        dialog.dispose();
                    } catch (ExecutionException ex) {
                        message.setText("Error: " + ex.getCause().getMessage());
                        save.setEnabled(true);
                    } catch (InterruptedException ex) {
                        Thread.currentThread().interrupt();
                    }
                }
            }.execute();
        });

        JPanel form = new JPanel(new GridLayout(0, 1, 4, 4));
        form.setBorder(javax.swing.BorderFactory.createEmptyBorder(12, 12, 12, 12));
        form.add(classified);
        form.add(new JLabel("Grupos FODMAP que contiene:"));
        for (JCheckBox box : groupBoxes) {
            form.add(box);
        }
        form.add(new JLabel("Porción / nota:"));
        form.add(serving);
        form.add(new JLabel("Fuente:"));
        form.add(source);
        form.add(message);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttons.add(cancel);
        buttons.add(save);

        dialog.add(form, BorderLayout.CENTER);
        dialog.add(buttons, BorderLayout.SOUTH);
        dialog.pack();
        dialog.setLocationRelativeTo(parent);
        dialog.setVisible(true); // al ser modal, aquí espera hasta que se cierre

        return saved[0];
    }
}
package com.tripatrack.admin;

import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;

public class AdminApp {

    public static void main(String[] args) {
        SwingUtilities.invokeLater(AdminApp::start);
    }

    private static void start() {
        JPasswordField keyField = new JPasswordField(20);
        int option = JOptionPane.showConfirmDialog(null, keyField, "Clave de administrador",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (option != JOptionPane.OK_OPTION) {
            System.exit(0);
        }
        ApiClient api = new ApiClient(new String(keyField.getPassword()));

        String[] columns = {"Nombre", "Clasificado", "Grupos FODMAP", "Porción / nota", "Fuente"};
        DefaultTableModel model = new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        JTable table = new JTable(model);
        table.setRowHeight(24);

        // Lo que se está mostrando: la fila N de la tabla es el elemento N de esta lista
        List<ApiClient.Ingredient> shown = new ArrayList<>();

        JLabel status = new JLabel(" ");
        JButton reload = new JButton("Recargar");

        Runnable load = () -> {
            reload.setEnabled(false);
            status.setText("Cargando...");
            new SwingWorker<List<ApiClient.Ingredient>, Void>() {
                @Override
                protected List<ApiClient.Ingredient> doInBackground() throws Exception {
                    return api.listIngredients();
                }

                @Override
                protected void done() {
                    try {
                        List<ApiClient.Ingredient> ingredients = get();
                        shown.clear();
                        shown.addAll(ingredients);
                        model.setRowCount(0);
                        int pending = 0;
                        for (ApiClient.Ingredient i : ingredients) {
                            if (!i.classified()) {
                                pending++;
                            }
                            model.addRow(new Object[]{
                                    i.name(),
                                    i.classified() ? "Sí" : "No",
                                    String.join(", ", i.groups()),
                                    i.servingNote(),
                                    i.source() == null ? "—" : i.source()
                            });
                        }
                        status.setText(ingredients.size() + " ingredientes · " + pending
                                + " sin clasificar · doble clic en una fila para editar");
                    } catch (ExecutionException e) {
                        status.setText("Error: " + e.getCause().getMessage());
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    } finally {
                        reload.setEnabled(true);
                    }
                }
            }.execute();
        };
        reload.addActionListener(e -> load.run());

        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                int row = table.getSelectedRow();
                if (e.getClickCount() == 2 && row >= 0) {
                    ApiClient.Ingredient selected = shown.get(row);
                    if (IngredientDialog.show(table, api, selected)) {
                        load.run();
                    }
                }
            }
        });

        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT));
        top.add(reload);

        JFrame frame = new JFrame("TripaTrack · Administración");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.add(top, BorderLayout.NORTH);
        frame.add(new JScrollPane(table), BorderLayout.CENTER);
        frame.add(status, BorderLayout.SOUTH);
        frame.setSize(1100, 600);
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);

        load.run();
    }
}
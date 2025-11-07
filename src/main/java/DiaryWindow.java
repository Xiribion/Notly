import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Font;
import java.io.File;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;

import com.github.lgooddatepicker.components.DatePicker;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;

/*
 * DiaryWindow.java
 * -----------------
 * Interfaz gráfica (Swing) que permite al usuario ver y escribir entradas
 * en su diario personal. Las entradas se guardan en formato JSON en disco.
 *
 * Puntos clave para principiantes:
 * - Usa `DatePicker` (LGoodDatePicker) para seleccionar la fecha.
 * - Las entradas se filtran por la fecha seleccionada (ver getEntriesForDate).
 * - `LocalDateTimeAdapter` se registra en Gson para serializar fechas.
 * - `show()` crea o reutiliza una ventana para no abrir múltiples instancias.
 *
 * Partes importantes del código:
 * - loadEntries(): lee `notly-diary.json` y carga la lista `entries`.
 * - saveEntries(): escribe la lista `entries` en disco.
 * - getEntriesForDate(LocalDate): devuelve solo entradas del día solicitado.
 */
public class DiaryWindow {
    private static final String DIARY_FILE = "notly-diary.json";
    private static List<DiaryEntry> entries = new ArrayList<>();
    // Ventana principal del diario (se reutiliza si ya está abierta)
    private static javax.swing.JFrame frame;
    private static final String[] MOODS = {
        "😊 Feliz", "😌 Tranquilo", "🤔 Reflexivo", "😔 Triste",
        "😤 Frustrado", "😴 Cansado", "🥳 Entusiasmado", "😎 Confiado"
    };

    static {
        loadEntries();
    }

    private static void loadEntries() {
        try {
            File file = new File(DIARY_FILE);
            if (file.exists()) {
                Gson gson = new GsonBuilder()
                    .registerTypeAdapter(LocalDateTime.class, new LocalDateTimeAdapter())
                    .create();
                Type type = new TypeToken<List<DiaryEntry>>(){}.getType();
                String json = Files.readString(file.toPath());
                entries = gson.fromJson(json, type);
                if (entries == null) entries = new ArrayList<>();
            }
        } catch (Exception e) {
            System.err.println("Error cargando el diario: " + e.getMessage());
        }
    }

    private static void saveEntries() {
        try {
            Gson gson = new GsonBuilder()
                .registerTypeAdapter(LocalDateTime.class, new LocalDateTimeAdapter())
                .setPrettyPrinting()
                .create();
            String json = gson.toJson(entries);
            Files.writeString(new File(DIARY_FILE).toPath(), json);
        } catch (Exception e) {
            System.err.println("Error guardando el diario: " + e.getMessage());
        }
    }

    public static void show() {
        System.out.println("=== Intentando abrir ventana del diario ===");

        if (frame != null && frame.isVisible()) {
            System.out.println("La ventana del diario ya está abierta, trayéndola al frente");
            frame.toFront();
            return;
        }

        SwingUtilities.invokeLater(() -> {
            // Crear la ventana
            frame = new JFrame("Notly - Diario Personal");
            frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
            frame.setLayout(new BorderLayout(12, 12));
            frame.getRootPane().setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));

            // Panel izquierdo con calendario y lista de entradas
            JPanel leftPanel = new JPanel(new BorderLayout(8, 8));

            // Calendario
            DatePicker datePicker = new DatePicker();
            datePicker.getSettings().setLocale(Locale.of("es", "ES"));
            leftPanel.add(datePicker, BorderLayout.NORTH);

            // Lista de entradas anteriores (filtradas por la fecha seleccionada)
            DefaultListModel<String> listModel = new DefaultListModel<>();
            JList<String> entriesList = new JList<>(listModel);
            entriesList.setFont(entriesList.getFont().deriveFont(12f));
            JScrollPane listScroll = new JScrollPane(entriesList);
            listScroll.setBorder(BorderFactory.createTitledBorder("Entradas anteriores"));
            leftPanel.add(listScroll, BorderLayout.CENTER);

            // Inicializar lista con la fecha seleccionada (o hoy si es null)
            LocalDate initialDate = datePicker.getDate() != null ? datePicker.getDate() : LocalDate.now();
            List<DiaryEntry> initialEntries = getEntriesForDate(initialDate);
            populateListModel(listModel, initialEntries);
            // Actualizar lista cuando cambie la fecha en el DatePicker
            datePicker.addDateChangeListener(ev -> {
                LocalDate newDate = ev.getNewDate() != null ? ev.getNewDate() : LocalDate.now();
                List<DiaryEntry> dayEntries = getEntriesForDate(newDate);
                populateListModel(listModel, dayEntries);
            });

            // Panel derecho para escribir
            JPanel rightPanel = new JPanel(new BorderLayout(8, 8));

            // Selector de estado de ánimo
            JComboBox<String> moodSelector = new JComboBox<>(MOODS);
            moodSelector.setFont(moodSelector.getFont().deriveFont(13f));
            rightPanel.add(moodSelector, BorderLayout.NORTH);

            // Área de texto
            JTextArea textArea = new JTextArea(10, 30);
            textArea.setLineWrap(true);
            textArea.setWrapStyleWord(true);
            textArea.setFont(new Font("Dialog", Font.PLAIN, 14));
            JScrollPane textScroll = new JScrollPane(textArea);
            textScroll.setBorder(BorderFactory.createTitledBorder("¿Cómo te sientes hoy?"));
            rightPanel.add(textScroll, BorderLayout.CENTER);

            // Botón guardar
            JButton saveButton = new JButton("💾 Guardar entrada");
            saveButton.setBackground(new Color(51, 153, 255));
            saveButton.setForeground(Color.WHITE);
            saveButton.setFocusPainted(false);
            saveButton.setBorder(BorderFactory.createEmptyBorder(8, 16, 8, 16));
            saveButton.addActionListener(e -> {
                if (textArea.getText().trim().isEmpty()) {
                    JOptionPane.showMessageDialog(frame,
                        "Por favor escribe algo en tu diario",
                        "Entrada vacía",
                        JOptionPane.WARNING_MESSAGE);
                    return;
                }
                // Guardar la entrada asociada a la fecha seleccionada en el DatePicker
                LocalDate selDate = datePicker.getDate() != null ? datePicker.getDate() : LocalDate.now();
                LocalDateTime entryDateTime = selDate.atTime(LocalTime.now());
                DiaryEntry entry = new DiaryEntry(
                    entryDateTime,
                    textArea.getText().trim(),
                    (String) moodSelector.getSelectedItem()
                );
                entries.add(entry);
                saveEntries();
                // Actualizar la lista para la fecha seleccionada
                List<DiaryEntry> dayEntries = getEntriesForDate(selDate);
                populateListModel(listModel, dayEntries);
                textArea.setText("");
                JOptionPane.showMessageDialog(frame,
                    "Entrada guardada correctamente",
                    "Éxito",
                    JOptionPane.INFORMATION_MESSAGE);
            });
            rightPanel.add(saveButton, BorderLayout.SOUTH);

            // When selecting an entry, show it in the editor
            entriesList.addListSelectionListener(e -> {
                if (!e.getValueIsAdjusting()) {
                    int idx = entriesList.getSelectedIndex();
                    LocalDate curDate = datePicker.getDate() != null ? datePicker.getDate() : LocalDate.now();
                    List<DiaryEntry> dayEntries = getEntriesForDate(curDate);
                    if (idx >= 0 && idx < dayEntries.size()) {
                        DiaryEntry de = dayEntries.get(idx);
                        textArea.setText(de.getContent());
                        moodSelector.setSelectedItem(de.getMood());
                    }
                }
            });

            // Split pane para dividir la ventana
            JSplitPane splitPane = new JSplitPane(
                JSplitPane.HORIZONTAL_SPLIT,
                leftPanel,
                rightPanel
            );
            splitPane.setResizeWeight(0.4);
            frame.add(splitPane, BorderLayout.CENTER);

            // Configurar y mostrar ventana
            frame.setSize(800, 600);
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);
            System.out.println("Ventana del diario abierta correctamente");
        });
    }

    private static void updateEntriesList(DefaultListModel<String> model) {
        model.clear();
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern(
            "d 'de' MMMM, HH:mm", Locale.of("es", "ES"));

        for (DiaryEntry entry : entries) {
            String preview = entry.getContent().length() > 30
                ? entry.getContent().substring(0, 30) + "..."
                : entry.getContent();
            model.addElement(entry.getDate().format(formatter) +
                " - " + entry.getMood() + "\n" + preview);
        }
    }

    // --- Helpers para filtrado por fecha ---
    private static List<DiaryEntry> getEntriesForDate(LocalDate date) {
        List<DiaryEntry> out = new ArrayList<>();
        for (DiaryEntry de : entries) {
            if (de.getDate() != null && de.getDate().toLocalDate().equals(date)) {
                out.add(de);
            }
        }
        out.sort((a, b) -> a.getDate().compareTo(b.getDate()));
        return out;
    }

    private static void populateListModel(DefaultListModel<String> model, List<DiaryEntry> list) {
        model.clear();
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("HH:mm", Locale.of("es", "ES"));
        for (DiaryEntry entry : list) {
            String preview = entry.getContent().length() > 40 ? entry.getContent().substring(0, 40) + "..." : entry.getContent();
            model.addElement(entry.getDate().format(formatter) + " - " + entry.getMood() + " - " + preview);
        }
    }
}
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.Image;
import java.awt.SystemTray;
import java.awt.TrayIcon;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Type;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

import javax.imageio.ImageIO;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

 public class NotlyApp {
    /**
     * NotlyApp.java
     * --------------
     * Clase principal de la aplicación. Maneja:
     * - Carga de frases desde `quotes.json`.
     * - Configuración de notificaciones diarias (guardar/leer config).
     * - Icono y menú en la bandeja del sistema (SystemTray).
     * - Ventanas principales de la aplicación (menú principal y ajustes).
     *
     * Consejos para principiantes:
     * - `main()` inicializa el Look and Feel y lanza la UI en el hilo de Swing.
     * - Muchas operaciones de UI deben ejecutarse en el Event Dispatch Thread
     *   usando `SwingUtilities.invokeLater(...)` (evita problemas de concurrencia).
     * - Los métodos `loadConfig`/`saveConfig` usan Gson para serializar la configuración.
     */
     private static final String QUOTES_FILE = "src/main/resources/quotes.json";
     private static final String CONFIG_FILE = "notly-config.json";
     private static List<Quote> quotes;
     private static final Random random = new Random();
     private static TrayIcon trayIcon;
     private static ScheduledExecutorService scheduler;
     private static ScheduledFuture<?> scheduledTask;
     private static int scheduledHour = 9;
     private static int scheduledMinute = 0;
     private static boolean enabled = true;

     // Clase para serializar/deserializar configuración
     private static class Config {
         int hour = 9;
         int minute = 0;
         boolean enabled = true;
         
         Config(int h, int m, boolean e) {
             hour = h;
             minute = m;
             enabled = e;
         }
         }
     private NotlyApp() {
         loadQuotes();
         loadConfig();
         setupSystemTray();
         // inicializar scheduler
         scheduler = Executors.newScheduledThreadPool(1);
         // Programación por defecto a las 09:00
         if (enabled) {
             scheduleNotifications(scheduledHour, scheduledMinute);
         }
    }

    // Componente personalizado: tarjeta (note card) para mostrar el mensaje del día
    private static class NoteCard extends javax.swing.JPanel {
        private javax.swing.JTextArea textArea;

        NoteCard(String text) {
            setOpaque(false);
            setLayout(new java.awt.BorderLayout());
            textArea = new javax.swing.JTextArea(text);
            textArea.setLineWrap(true);
            textArea.setWrapStyleWord(true);
            textArea.setEditable(false);
            textArea.setOpaque(false);
            textArea.setFont(textArea.getFont().deriveFont(14f));
            textArea.setBorder(javax.swing.BorderFactory.createEmptyBorder(8, 12, 8, 12));
            // Añadir un pequeño contenedor para mantener padding interior
            javax.swing.JPanel inner = new javax.swing.JPanel(new java.awt.BorderLayout());
            inner.setOpaque(false);
            inner.setBorder(javax.swing.BorderFactory.createEmptyBorder(8, 8, 8, 8));
            inner.add(textArea, java.awt.BorderLayout.CENTER);
            setBorder(javax.swing.BorderFactory.createEmptyBorder(12, 12, 12, 12));
            add(inner, java.awt.BorderLayout.CENTER);
        }

        @Override
        protected void paintComponent(java.awt.Graphics g) {
            int shadowSize = 6;
            int arc = 16;
            int w = getWidth();
            int h = getHeight();

            java.awt.Graphics2D g2 = (java.awt.Graphics2D) g.create();
            g2.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);

            // Dibujar sombra (sutil)
            g2.setColor(new java.awt.Color(0, 0, 0, 30));
            for (int i = 0; i < shadowSize; i++) {
                g2.fillRoundRect(i, i + 2, w - i * 2 - 2, h - i * 2 - 6, arc, arc);
            }

            // Dibujar fondo de la tarjeta
            g2.setColor(java.awt.Color.WHITE);
            g2.fillRoundRect(0, 0, w - 6, h - 6, arc, arc);

            // Borde suave
            g2.setColor(new java.awt.Color(220, 220, 220));
            g2.drawRoundRect(0, 0, w - 6, h - 6, arc, arc);

            g2.dispose();
            super.paintComponent(g);
        }

        @Override
        public java.awt.Dimension getPreferredSize() {
            return new java.awt.Dimension(420, 140);
        }
    }

    private static void loadQuotes() {
        try {
            Gson gson = new Gson();
            Type type = new TypeToken<Map<String, List<Quote>>>(){}.getType();
            Map<String, List<Quote>> data = gson.fromJson(new FileReader(QUOTES_FILE), type);
            quotes = data.get("quotes");
            System.out.println("Cargadas " + (quotes == null ? 0 : quotes.size()) + " frases desde " + QUOTES_FILE);
        } catch (java.io.FileNotFoundException e) {
            System.out.println("Error: No se encuentra el archivo " + QUOTES_FILE + ": " + e.getMessage());
            System.exit(1);
        } catch (com.google.gson.JsonSyntaxException e) {
            System.out.println("Error: JSON inválido en " + QUOTES_FILE + ": " + e.getMessage());
            System.exit(1);
        }
    }

    private static void loadConfig() {
        try {
            File configFile = new File(CONFIG_FILE);
            if (configFile.exists()) {
                Gson gson = new Gson();
                Config config = gson.fromJson(new FileReader(configFile), Config.class);
                scheduledHour = config.hour;
                scheduledMinute = config.minute;
                enabled = config.enabled;
                System.out.println("Configuración cargada: " + scheduledHour + ":" + scheduledMinute + " (enabled=" + enabled + ")");
            }
        } catch (java.io.FileNotFoundException e) {
            System.out.println("Error: No se encuentra el archivo " + CONFIG_FILE + ": " + e.getMessage());
        } catch (com.google.gson.JsonSyntaxException e) {
            System.out.println("Error: JSON inválido en " + CONFIG_FILE + ": " + e.getMessage());
        }
    }

    private static void saveConfig() {
        try {
            Gson gson = new Gson();
            Config config = new Config(scheduledHour, scheduledMinute, enabled);
            String json = gson.toJson(config);
            java.nio.file.Files.writeString(new File(CONFIG_FILE).toPath(), json);
            showInfoNotification("Configuración guardada", 
                "La alarma está " + (enabled ? "activada" : "desactivada") + 
                (enabled ? " para las " + String.format("%02d:%02d", scheduledHour, scheduledMinute) : ""));
        } catch (java.io.IOException e) {
            System.out.println("Error guardando configuración: " + e.getMessage());
            showErrorNotification("Error", "No se pudo guardar la configuración");
        } catch (SecurityException e) {
            System.out.println("Error de permisos guardando configuración: " + e.getMessage());
            showErrorNotification("Error", "No hay permisos para guardar la configuración");
        }
    }

    private static void showInfoNotification(String title, String message) {
        if (trayIcon != null) {
            trayIcon.displayMessage(title, message, TrayIcon.MessageType.INFO);
        }
    }

    private static void showErrorNotification(String title, String message) {
        if (trayIcon != null) {
            trayIcon.displayMessage(title, message, TrayIcon.MessageType.ERROR);
        }
    }

    private static void setupSystemTray() {
        try {
            System.out.println("Inicializando SystemTray...");
            if (GraphicsEnvironment.isHeadless()) {
                System.out.println("Entorno headless: no se puede usar SystemTray");
                return;
            }
            if (!SystemTray.isSupported()) {
                System.out.println("SystemTray no está soportado");
                return;
            }
            SystemTray tray = SystemTray.getSystemTray();

            Image image = null;
            // Intentar cargar icono desde recursos empaquetados
            try (InputStream is = NotlyApp.class.getResourceAsStream("/icon.png")) {
                if (is != null) {
                    image = ImageIO.read(is);
                    System.out.println("Icono cargado desde recursos (/icon.png)");
                }
            } catch (java.io.IOException ex) {
                System.out.println("No se pudo leer icono desde recursos: " + ex.getMessage());
            } catch (IllegalArgumentException ex) {
                System.out.println("Formato de imagen inválido en recursos: " + ex.getMessage());
            }

            // Si no está en recursos, intentar archivo en working dir
            if (image == null) {
                File f = new File("icon.png");
                if (f.exists()) {
                    try {
                        image = ImageIO.read(f);
                        System.out.println("Icono cargado desde archivo icon.png");
                    } catch (IOException | IllegalArgumentException ex) {
                        System.out.println("No se pudo leer icon.png desde disco: " + ex.getMessage());
                    }
                }
            }

            // Si sigue siendo null, crear un icono simple en memoria
            if (image == null) {
                System.out.println("No se encontró icon.png — se usará icono por defecto");
                BufferedImage bi = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
                Graphics2D g = bi.createGraphics();
                g.setColor(Color.BLUE);
                g.fillRect(0, 0, 16, 16);
                g.setColor(Color.WHITE);
                g.drawString("N", 4, 12);
                g.dispose();
                image = bi;
            }

            trayIcon = new TrayIcon(image, "Notly");
            trayIcon.setImageAutoSize(true);
            
            // Agregar doble clic para abrir la ventana principal
            trayIcon.addActionListener(e -> {
                System.out.println("Abriendo ventana principal por doble clic...");
                showMainMenuWindow();
            });

            System.out.println("Creando menú de la bandeja del sistema...");
            java.awt.PopupMenu popup = new java.awt.PopupMenu();

            // Crear menú principal
            java.awt.MenuItem headerItem = new java.awt.MenuItem("⚡ Notly");
            headerItem.setEnabled(false);
            java.awt.MenuItem diaryItem = new java.awt.MenuItem("📔 Mi Diario");
            diaryItem.setFont(java.awt.Font.decode(null).deriveFont(java.awt.Font.BOLD));
            
            java.awt.MenuItem configItem = new java.awt.MenuItem("🛠 Ajustes");
            java.awt.MenuItem infoItem = new java.awt.MenuItem("ℹ️ Acerca de");
            java.awt.MenuItem exitItem = new java.awt.MenuItem("⏻ Salir");
            
            System.out.println("Configurando listeners del menú...");

            configItem.addActionListener(ev -> {
                System.out.println("Click en Ajustes");
                NotlyApp.showSettingsWindow();
            });
            diaryItem.addActionListener(ev -> {
                System.out.println("Click en Mi Diario - Abriendo ventana...");
                DiaryWindow.show();
            });
            infoItem.addActionListener(ev -> {
                System.out.println("Click en Acerca de");
                javax.swing.JOptionPane.showMessageDialog(null, "Notly v2.0\nTu asistente de frases motivacionales futurista", "Acerca de Notly", javax.swing.JOptionPane.INFORMATION_MESSAGE);
            });
            exitItem.addActionListener(ev -> {
                try {
                    if (scheduledTask != null) scheduledTask.cancel(false);
                    if (scheduler != null) scheduler.shutdownNow();
                    tray.remove(trayIcon);
                } catch (Exception ex) {
                    System.out.println("Error al salir: " + ex.getMessage());
                }
                System.exit(0);
            });

            System.out.println("Agregando items al menú...");
            // Agregar items directamente al popup menu
            popup.add(headerItem);
            popup.addSeparator();
            popup.add(diaryItem);
            System.out.println("Item Mi Diario agregado al menú");
            popup.addSeparator();
            popup.add(configItem);
            popup.addSeparator();
            popup.add(infoItem);
            popup.addSeparator();
            popup.add(exitItem);
            System.out.println("Menú configurado completamente");

            popup.addSeparator();
            java.awt.MenuItem credits = new java.awt.MenuItem("✨ Powered by Notly");
            credits.setEnabled(false);
            popup.add(credits);

            trayIcon.setPopupMenu(popup);
            trayIcon.addActionListener(ev -> NotlyApp.showMainMenuWindow());

            tray.add(trayIcon);
            System.out.println("Tray icon agregado correctamente con menú");
        } catch (java.awt.AWTException | SecurityException e) {
            System.err.println("Error crítico en SystemTray: " + e.getMessage());
        }
    }

    /**
     * Schedule notifications everyday at given hour/minute.
     */
    private static void scheduleNotifications(int hour, int minute) {
        // store
        scheduledHour = hour;
        scheduledMinute = minute;
        enabled = true;

        // save to disk
        saveConfig();

        // cancel previous
        if (scheduledTask != null && !scheduledTask.isCancelled()) {
            scheduledTask.cancel(false);
        }

        if (scheduler == null || scheduler.isShutdown()) {
            scheduler = Executors.newScheduledThreadPool(1);
        }

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime nextRun = now.withHour(hour).withMinute(minute).withSecond(0).withNano(0);
        if (!nextRun.isAfter(now)) {
            nextRun = nextRun.plusDays(1);
        }

        long initialDelay = Duration.between(now, nextRun).toMillis();
        long period = TimeUnit.DAYS.toMillis(1);

        scheduledTask = scheduler.scheduleAtFixedRate(NotlyApp::showNotification, initialDelay, period, TimeUnit.MILLISECONDS);
        System.out.println("Notificaciones programadas a las " + String.format("%02d:%02d", hour, minute) + ". Próxima: " + nextRun);
    }

    private static void showNotification() {
        if (quotes != null && !quotes.isEmpty()) {
            Quote randomQuote = quotes.get(random.nextInt(quotes.size()));
            String message = randomQuote.toString();
            try {
                if (trayIcon != null) {
                    trayIcon.displayMessage("Frase del día", message, TrayIcon.MessageType.INFO);
                    System.out.println("Notificación enviada a bandeja: " + message);
                } else {
                    // Si no hay bandeja disponible, escribir en consola
                    System.out.println("Notificación (console fallback): " + message);
                }
            } catch (Exception e) {
                System.out.println("Error mostrando notificación: " + e.getMessage());
            }
        } else {
            System.out.println("No hay frases cargadas para mostrar notificación");
        }
    }

    public static void main(String[] args) {
        try {
            System.setProperty("apple.laf.useScreenMenuBar", "true");
            com.formdev.flatlaf.FlatLightLaf.setup();
            javax.swing.UIManager.setLookAndFeel(new com.formdev.flatlaf.FlatLightLaf());
            
            // Configurar propiedades del sistema para mejorar la apariencia del menú
            System.setProperty("swing.systemlaf", "javax.swing.plaf.nimbus.NimbusLookAndFeel");
            
            System.out.println("Look and Feel configurado correctamente");
        } catch (javax.swing.UnsupportedLookAndFeelException e) {
            System.err.println("No se pudo establecer el tema FlatLaf: " + e.getMessage());
        }
        
        loadQuotes();
        loadConfig();
        setupSystemTray();
        scheduler = Executors.newScheduledThreadPool(1);
        if (enabled) {
            scheduleNotifications(scheduledHour, scheduledMinute);
        }
        javax.swing.SwingUtilities.invokeLater(() -> showMainMenuWindow());
    }

    // Ventana principal con menú para acceder a configuración y mensaje de hoy
    private static void showMainMenuWindow() {
        javax.swing.JFrame frame = new javax.swing.JFrame("Notly");
        frame.setDefaultCloseOperation(javax.swing.JFrame.DISPOSE_ON_CLOSE);
        frame.setLayout(new java.awt.BorderLayout(12, 12));
        frame.getRootPane().setBorder(javax.swing.BorderFactory.createEmptyBorder(16, 16, 16, 16));

        // Menú moderno con iconos
        javax.swing.JMenuBar menuBar = new javax.swing.JMenuBar();
        menuBar.setBorder(javax.swing.BorderFactory.createEmptyBorder(2, 2, 2, 2));
        
        javax.swing.JMenu menu = new javax.swing.JMenu("⚙️ Menú");
        menu.setFont(menu.getFont().deriveFont(java.awt.Font.PLAIN, 13));
        
    javax.swing.JMenuItem configItem = new javax.swing.JMenuItem("🛠️ Configuración");
    configItem.setFont(configItem.getFont().deriveFont(java.awt.Font.PLAIN, 13));
        
    javax.swing.JMenuItem diaryMenuItem = new javax.swing.JMenuItem("📔 Mi Diario");
    diaryMenuItem.setFont(diaryMenuItem.getFont().deriveFont(java.awt.Font.PLAIN, 13));
        
    javax.swing.JMenuItem exitItem = new javax.swing.JMenuItem("⏻ Salir");
    exitItem.setFont(exitItem.getFont().deriveFont(java.awt.Font.PLAIN, 13));

    configItem.addActionListener(e -> showSettingsWindow());
    diaryMenuItem.addActionListener(e -> DiaryWindow.show());
    exitItem.addActionListener(e -> frame.dispose());

    menu.add(configItem);
    menu.add(diaryMenuItem);
    menu.addSeparator();
    menu.add(exitItem);
        menuBar.add(menu);
        frame.setJMenuBar(menuBar);

        String mensaje = "No hay frase disponible";
        if (quotes != null && !quotes.isEmpty()) {
            mensaje = quotes.get(random.nextInt(quotes.size())).toString();
        }
        
        // Componentes modernos con mejor espaciado y tipografía
        javax.swing.JLabel welcome = new javax.swing.JLabel("✨ Bienvenido a Notly", javax.swing.SwingConstants.CENTER);
        welcome.setFont(welcome.getFont().deriveFont(java.awt.Font.BOLD, 20));
        welcome.setForeground(new java.awt.Color(51, 153, 255));
        welcome.setBorder(javax.swing.BorderFactory.createEmptyBorder(0, 0, 16, 0));
        
        javax.swing.JLabel fraseLabel = new javax.swing.JLabel("💭 Mensaje de hoy", javax.swing.SwingConstants.CENTER);
        fraseLabel.setFont(fraseLabel.getFont().deriveFont(java.awt.Font.BOLD, 14));
        fraseLabel.setBorder(javax.swing.BorderFactory.createEmptyBorder(8, 0, 8, 0));
        
        // Área del mensaje mejorada: tarjeta (note card) con borde redondeado y sombra
        NoteCard noteCard = new NoteCard(mensaje);

        // Panel central con diseño vertical
        javax.swing.JPanel centerPanel = new javax.swing.JPanel();
        centerPanel.setLayout(new javax.swing.BoxLayout(centerPanel, javax.swing.BoxLayout.Y_AXIS));
        
    // Configurar alineación de componentes
        welcome.setAlignmentX(java.awt.Component.CENTER_ALIGNMENT);
        fraseLabel.setAlignmentX(java.awt.Component.CENTER_ALIGNMENT);
    noteCard.setAlignmentX(java.awt.Component.CENTER_ALIGNMENT);
        
    centerPanel.add(welcome);
    centerPanel.add(fraseLabel);
    centerPanel.add(noteCard);

        frame.add(centerPanel, java.awt.BorderLayout.CENTER);
        frame.setSize(450, 300);
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
    }

    // Ventana de depuración simple para verificar visualmente la UI
    /**
     * Muestra la ventana de configuración de la alarma (hora/minuto, activar, probar)
     */
    private static void showSettingsWindow() {
        javax.swing.SwingUtilities.invokeLater(() -> {
            // Crear y configurar la ventana principal
            javax.swing.JFrame frame = new javax.swing.JFrame("Notly - Configuración");
            frame.setDefaultCloseOperation(javax.swing.JFrame.DISPOSE_ON_CLOSE);
            frame.setLayout(new java.awt.BorderLayout(12, 12));
            frame.getRootPane().setBorder(javax.swing.BorderFactory.createEmptyBorder(8, 8, 8, 8));

            // Panel principal con diseño más organizado
            javax.swing.JPanel mainPanel = new javax.swing.JPanel();
            mainPanel.setLayout(new java.awt.GridBagLayout());
            java.awt.GridBagConstraints gbc = new java.awt.GridBagConstraints();
            gbc.insets = new java.awt.Insets(8, 8, 8, 8);
            gbc.fill = java.awt.GridBagConstraints.HORIZONTAL;

            // Título de la sección de tiempo con icono
            javax.swing.JLabel titleLabel = new javax.swing.JLabel("⏰ Horario de notificación");
            titleLabel.setFont(titleLabel.getFont().deriveFont(java.awt.Font.BOLD, 16));
            titleLabel.setForeground(new java.awt.Color(51, 153, 255));
            gbc.gridwidth = 2;
            gbc.gridx = 0; gbc.gridy = 0;
            mainPanel.add(titleLabel, gbc);

            // Panel para hora y minuto con SpinnerDateModel
            java.util.Calendar calendar = java.util.Calendar.getInstance();
            calendar.set(java.util.Calendar.HOUR_OF_DAY, scheduledHour);
            calendar.set(java.util.Calendar.MINUTE, scheduledMinute);
            javax.swing.JSpinner timeSpinner = new javax.swing.JSpinner(new javax.swing.SpinnerDateModel(
                calendar.getTime(), null, null, java.util.Calendar.MINUTE));
            javax.swing.JSpinner.DateEditor timeEditor = new javax.swing.JSpinner.DateEditor(timeSpinner, "HH:mm");
            timeSpinner.setEditor(timeEditor);
            gbc.gridwidth = 2;
            gbc.gridx = 0; gbc.gridy = 1;
            mainPanel.add(timeSpinner, gbc);

            // Checkbox con mejor estilo
            javax.swing.JCheckBox cbEnabled = new javax.swing.JCheckBox("Activar notificaciones diarias", enabled);
            cbEnabled.setFont(cbEnabled.getFont().deriveFont(12f));
            gbc.gridwidth = 2;
            gbc.gridx = 0; gbc.gridy = 2;
            mainPanel.add(cbEnabled, gbc);

            // Label de próxima notificación con estilo mejorado
            javax.swing.JLabel lblNext = new javax.swing.JLabel();
            lblNext.setFont(lblNext.getFont().deriveFont(12f));
            lblNext.setBorder(javax.swing.BorderFactory.createEmptyBorder(8, 0, 8, 0));
            gbc.gridwidth = 2;
            gbc.gridx = 0; gbc.gridy = 3;
            mainPanel.add(lblNext, gbc);

            // Panel de botones con diseño moderno
            javax.swing.JPanel btnPanel = new javax.swing.JPanel();
            btnPanel.setLayout(new java.awt.GridBagLayout());
            btnPanel.setBorder(javax.swing.BorderFactory.createEmptyBorder(16, 16, 16, 16));

            java.awt.GridBagConstraints btnGbc = new java.awt.GridBagConstraints();
            btnGbc.fill = java.awt.GridBagConstraints.HORIZONTAL;
            btnGbc.insets = new java.awt.Insets(0, 4, 0, 4);
            btnGbc.weightx = 1.0;
            
            // Botón de prueba con estilo moderno
            javax.swing.JButton btnTest = new javax.swing.JButton("🔔 Probar notificación");
            btnTest.setFont(btnTest.getFont().deriveFont(12f));
            btnTest.setFocusPainted(false);
            btnTest.setBorder(javax.swing.BorderFactory.createCompoundBorder(
                javax.swing.BorderFactory.createLineBorder(new java.awt.Color(200, 200, 200), 1),
                javax.swing.BorderFactory.createEmptyBorder(8, 16, 8, 16)
            ));
            btnGbc.gridx = 0;
            btnPanel.add(btnTest, btnGbc);
            
            // Botón de guardar con estilo destacado
            javax.swing.JButton btnSave = new javax.swing.JButton("💾 Guardar cambios");
            btnSave.setFont(btnSave.getFont().deriveFont(12f));
            btnSave.setBackground(new java.awt.Color(51, 153, 255));
            btnSave.setForeground(java.awt.Color.WHITE);
            btnSave.setFocusPainted(false);
            btnSave.setBorder(javax.swing.BorderFactory.createCompoundBorder(
                javax.swing.BorderFactory.createLineBorder(new java.awt.Color(41, 143, 245), 1),
                javax.swing.BorderFactory.createEmptyBorder(8, 16, 8, 16)
            ));
            btnGbc.gridx = 1;
            btnPanel.add(btnSave, btnGbc);

            // Acciones de los botones
            btnSave.addActionListener(e -> {
                java.util.Date date = (java.util.Date) timeSpinner.getValue();
                calendar.setTime(date);
                int h = calendar.get(java.util.Calendar.HOUR_OF_DAY);
                int m = calendar.get(java.util.Calendar.MINUTE);

                if (cbEnabled.isSelected()) {
                    scheduleNotifications(h, m);
                } else {
                    if (scheduledTask != null) scheduledTask.cancel(false);
                    if (scheduler != null) scheduler.shutdownNow();
                    enabled = false;
                    saveConfig();
                }
                updateNextNotificationLabel(lblNext, h, m, cbEnabled.isSelected());
            });

            btnTest.addActionListener(e -> showNotification());

            // Agregar todo a la ventana
            frame.add(mainPanel, java.awt.BorderLayout.CENTER);
            frame.add(btnPanel, java.awt.BorderLayout.SOUTH);

            // Inicializar label de próxima notificación
            updateNextNotificationLabel(lblNext, scheduledHour, scheduledMinute, enabled);

            // Configurar y mostrar ventana
            // Ajustar tamaño y mostrar ventana
            frame.pack();
            frame.setSize(new java.awt.Dimension(380, frame.getHeight()));
            frame.setLocationRelativeTo(null);
            frame.setResizable(false);
            frame.setVisible(true);
        });
    }

    private static void updateNextNotificationLabel(javax.swing.JLabel label, int hour, int minute, boolean isEnabled) {
        if (!isEnabled) {
            label.setText("Las notificaciones están desactivadas");
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime next = now.withHour(hour).withMinute(minute).withSecond(0).withNano(0);
        if (!next.isAfter(now)) next = next.plusDays(1);
        java.time.format.DateTimeFormatter formatter = java.time.format.DateTimeFormatter.ofPattern("EEEE d 'de' MMMM 'a las' HH:mm", java.util.Locale.of("es", "ES"));
        label.setText("Próxima notificación: " + next.format(formatter));
    }
}
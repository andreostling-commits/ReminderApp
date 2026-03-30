import javax.imageio.ImageIO;
import javax.sound.sampled.*;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.image.BufferedImage;
import java.io.BufferedInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

public class ReminderApp extends JFrame {

    private final JTextField messageField = new JTextField();
    private final JTextField timeField = new JTextField();

    private final DefaultListModel<Reminder> listModel = new DefaultListModel<>();
    private final JList<Reminder> reminderList = new JList<>(listModel);

    private final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(2);

    private final DateTimeFormatter inputTimeFormatter = DateTimeFormatter.ofPattern("HH:mm");
    private final DateTimeFormatter displayDateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private Clip currentClip;

    public ReminderApp() {
        setTitle("Påminnelse");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(980, 680);
        setMinimumSize(new Dimension(860, 580));
        setLocationRelativeTo(null);

        setIconImage(createClockImage(32, 32));

        BufferedImage backgroundImage = loadBackgroundImage();

        BackgroundPanel backgroundPanel = new BackgroundPanel(backgroundImage);
        backgroundPanel.setLayout(new BorderLayout());
        backgroundPanel.setBorder(new EmptyBorder(22, 22, 22, 22));
        setContentPane(backgroundPanel);

        RoundedPanel mainCard = new RoundedPanel(new Color(12, 18, 28, 190), 28);
        mainCard.setLayout(new BorderLayout(18, 18));
        mainCard.setBorder(new EmptyBorder(20, 20, 20, 20));

        mainCard.add(createHeaderPanel(), BorderLayout.NORTH);
        mainCard.add(createCenterPanel(), BorderLayout.CENTER);
        mainCard.add(createFooterPanel(), BorderLayout.SOUTH);

        backgroundPanel.add(mainCard, BorderLayout.CENTER);

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                scheduler.shutdownNow();
                stopCurrentClip();
            }
        });
    }

    private JPanel createHeaderPanel() {
        JPanel header = new JPanel(new BorderLayout(12, 0));
        header.setOpaque(false);

        JLabel iconLabel = new JLabel(new ImageIcon(createClockImage(52, 52)));

        JLabel titleLabel = new JLabel("Påminnelse");
        titleLabel.setFont(new Font("SansSerif", Font.BOLD, 29));
        titleLabel.setForeground(Color.WHITE);

        JLabel subtitleLabel = new JLabel("Skriv en text och en tid i formatet HH:mm, till exempel 13:00.");
        subtitleLabel.setFont(new Font("SansSerif", Font.PLAIN, 15));
        subtitleLabel.setForeground(new Color(226, 232, 240));

        JPanel textPanel = new JPanel();
        textPanel.setOpaque(false);
        textPanel.setLayout(new BoxLayout(textPanel, BoxLayout.Y_AXIS));
        textPanel.add(titleLabel);
        textPanel.add(Box.createVerticalStrut(4));
        textPanel.add(subtitleLabel);

        header.add(iconLabel, BorderLayout.WEST);
        header.add(textPanel, BorderLayout.CENTER);

        return header;
    }

    private JPanel createCenterPanel() {
        JPanel center = new JPanel(new BorderLayout(18, 18));
        center.setOpaque(false);

        RoundedPanel formCard = new RoundedPanel(new Color(255, 255, 255, 42), 24);
        formCard.setLayout(new GridBagLayout());
        formCard.setBorder(new EmptyBorder(18, 18, 18, 18));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(10, 10, 10, 10);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        JLabel messageLabel = new JLabel("Text");
        messageLabel.setFont(new Font("SansSerif", Font.BOLD, 17));
        messageLabel.setForeground(Color.WHITE);

        JLabel timeLabel = new JLabel("Tid (HH:mm)");
        timeLabel.setFont(new Font("SansSerif", Font.BOLD, 17));
        timeLabel.setForeground(Color.WHITE);

        styleTextField(messageField);
        styleTextField(timeField);

        messageField.setToolTipText("Exempel: Möte med teamet");
        timeField.setToolTipText("Exempel: 13:00");

        JButton addButton = new JButton("Lägg till påminnelse");
        JButton removeButton = new JButton("Ta bort vald");
        JButton testSoundButton = new JButton("Testa ljud");

        styleButton(addButton);
        styleButton(removeButton);
        styleButton(testSoundButton);

        addButton.addActionListener(e -> addReminder());
        removeButton.addActionListener(e -> removeSelectedReminder());
        testSoundButton.addActionListener(e -> playAlarm(true));

        messageField.addActionListener(e -> addReminder());
        timeField.addActionListener(e -> addReminder());

        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.weightx = 0;
        formCard.add(messageLabel, gbc);

        gbc.gridx = 1;
        gbc.gridy = 0;
        gbc.weightx = 1.0;
        formCard.add(messageField, gbc);

        gbc.gridx = 0;
        gbc.gridy = 1;
        gbc.weightx = 0;
        formCard.add(timeLabel, gbc);

        gbc.gridx = 1;
        gbc.gridy = 1;
        gbc.weightx = 1.0;
        formCard.add(timeField, gbc);

        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        buttonPanel.setOpaque(false);
        buttonPanel.add(addButton);
        buttonPanel.add(removeButton);
        buttonPanel.add(testSoundButton);

        gbc.gridx = 0;
        gbc.gridy = 2;
        gbc.gridwidth = 2;
        gbc.weightx = 1.0;
        formCard.add(buttonPanel, gbc);

        RoundedPanel listCard = new RoundedPanel(new Color(255, 255, 255, 28), 24);
        listCard.setLayout(new BorderLayout());
        listCard.setBorder(new EmptyBorder(14, 14, 14, 14));

        JLabel listTitle = new JLabel("Dina påminnelser");
        listTitle.setFont(new Font("SansSerif", Font.BOLD, 18));
        listTitle.setForeground(Color.WHITE);
        listTitle.setBorder(new EmptyBorder(0, 0, 10, 0));

        reminderList.setOpaque(false);
        reminderList.setCellRenderer(new ReminderRenderer());
        reminderList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        reminderList.setVisibleRowCount(8);

        JScrollPane scrollPane = new JScrollPane(reminderList);
        scrollPane.setOpaque(false);
        scrollPane.getViewport().setOpaque(false);
        scrollPane.setBorder(BorderFactory.createEmptyBorder());
        scrollPane.getVerticalScrollBar().setUnitIncrement(14);

        listCard.add(listTitle, BorderLayout.NORTH);
        listCard.add(scrollPane, BorderLayout.CENTER);

        center.add(formCard, BorderLayout.NORTH);
        center.add(listCard, BorderLayout.CENTER);

        return center;
    }

    private JPanel createFooterPanel() {
        JPanel footer = new JPanel(new BorderLayout());
        footer.setOpaque(false);

        JLabel infoLabel = new JLabel("Om tiden redan har passerat idag visas ett meddelande. Påminnelsen skjuts inte upp till nästa dag.");
        infoLabel.setFont(new Font("SansSerif", Font.PLAIN, 13));
        infoLabel.setForeground(new Color(226, 232, 240));

        footer.add(infoLabel, BorderLayout.WEST);
        return footer;
    }

    private void styleTextField(JTextField field) {
        field.setFont(new Font("SansSerif", Font.PLAIN, 16));
        field.setPreferredSize(new Dimension(260, 42));
        field.setBackground(new Color(255, 255, 255, 235));
        field.setForeground(new Color(25, 25, 25));
        field.setCaretColor(Color.BLACK);
        field.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(190, 200, 215), 1, true),
                new EmptyBorder(8, 12, 8, 12)
        ));
    }

    private void styleButton(JButton button) {
        button.setFocusPainted(false);
        button.setFont(new Font("SansSerif", Font.BOLD, 14));
        button.setBackground(new Color(245, 247, 250));
        button.setForeground(new Color(28, 32, 40));
        button.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(210, 216, 225), 1, true),
                new EmptyBorder(10, 16, 10, 16)
        ));
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    }

    private void addReminder() {
        String message = messageField.getText().trim();
        String timeText = timeField.getText().trim();

        if (message.isEmpty()) {
            showWarning("Skriv något i fältet Text.");
            return;
        }

        if (timeText.isEmpty()) {
            showWarning("Skriv en tid i formatet HH:mm.");
            return;
        }

        try {
            LocalTime reminderTime = LocalTime.parse(timeText, inputTimeFormatter);
            LocalDateTime now = LocalDateTime.now();
            LocalDateTime triggerDateTime = LocalDate.now().atTime(reminderTime);

            if (!triggerDateTime.isAfter(now)) {
                showWarning("Tiden har redan passerat idag. Välj en senare tid.");
                return;
            }

            Reminder reminder = new Reminder(message, triggerDateTime);
            long delayMillis = Duration.between(now, triggerDateTime).toMillis();

            reminder.future = scheduler.schedule(() -> triggerReminder(reminder), delayMillis, TimeUnit.MILLISECONDS);
            listModel.addElement(reminder);

            messageField.setText("");
            timeField.setText("");
            messageField.requestFocus();

        } catch (DateTimeParseException ex) {
            showWarning("Fel tidformat. Använd HH:mm, till exempel 09:30 eller 13:00.");
        }
    }

    private void removeSelectedReminder() {
        Reminder selected = reminderList.getSelectedValue();

        if (selected == null) {
            showWarning("Välj en påminnelse i listan först.");
            return;
        }

        if (selected.future != null && !selected.future.isDone()) {
            selected.future.cancel(false);
        }

        listModel.removeElement(selected);
    }

    private void triggerReminder(Reminder reminder) {
        reminder.done = true;

        SwingUtilities.invokeLater(() -> {
            int index = listModel.indexOf(reminder);
            if (index >= 0) {
                listModel.set(index, reminder);
            }

            playAlarm(false);
            showReminderPopup(reminder.message);
        });
    }

    private void showReminderPopup(String message) {
        JDialog dialog = new JDialog(this, "Påminnelse", true);
        dialog.setSize(430, 240);
        dialog.setLocationRelativeTo(this);
        dialog.setAlwaysOnTop(true);
        dialog.setLayout(new BorderLayout());
        dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);

        dialog.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                stopCurrentClip();
            }

            @Override
            public void windowClosed(WindowEvent e) {
                stopCurrentClip();
            }
        });

        RoundedPanel panel = new RoundedPanel(new Color(20, 26, 36), 24);
        panel.setLayout(new BorderLayout(10, 10));
        panel.setBorder(new EmptyBorder(20, 20, 20, 20));

        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        top.setOpaque(false);

        JLabel iconLabel = new JLabel(new ImageIcon(createClockImage(42, 42)));
        JLabel titleLabel = new JLabel("Dags nu");
        titleLabel.setFont(new Font("SansSerif", Font.BOLD, 22));
        titleLabel.setForeground(Color.WHITE);

        top.add(iconLabel);
        top.add(titleLabel);

        JTextArea messageArea = new JTextArea(message);
        messageArea.setWrapStyleWord(true);
        messageArea.setLineWrap(true);
        messageArea.setEditable(false);
        messageArea.setOpaque(false);
        messageArea.setForeground(new Color(230, 235, 242));
        messageArea.setFont(new Font("SansSerif", Font.PLAIN, 17));
        messageArea.setBorder(new EmptyBorder(8, 4, 8, 4));

        JButton okButton = new JButton("OK");
        styleButton(okButton);
        okButton.addActionListener(e -> {
            stopCurrentClip();
            dialog.dispose();
        });

        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        bottom.setOpaque(false);
        bottom.add(okButton);

        panel.add(top, BorderLayout.NORTH);
        panel.add(messageArea, BorderLayout.CENTER);
        panel.add(bottom, BorderLayout.SOUTH);

        dialog.setContentPane(panel);
        dialog.setVisible(true);
    }

    private void showWarning(String text) {
        JOptionPane.showMessageDialog(
                this,
                text,
                "Meddelande",
                JOptionPane.WARNING_MESSAGE
        );
    }

    private void showError(String text) {
        JOptionPane.showMessageDialog(
                this,
                text,
                "Fel",
                JOptionPane.ERROR_MESSAGE
        );
    }

    private void playAlarm(boolean showErrorDialog) {
        new Thread(() -> {
            try {
                stopCurrentClip();

                try (InputStream rawStream = openAssetStream("alarm.wav")) {
                    if (rawStream == null) {
                        handleSoundFailure(showErrorDialog,
                                "Kunde inte hitta alarm.wav. Lägg filen i src eller projektmappen.", null);
                        return;
                    }

                    try (BufferedInputStream bufferedStream = new BufferedInputStream(rawStream);
                         AudioInputStream sourceStream = AudioSystem.getAudioInputStream(bufferedStream)) {

                        AudioInputStream playableStream = createPlayableStream(sourceStream);
                        currentClip = AudioSystem.getClip();
                        currentClip.open(playableStream);
                        currentClip.setFramePosition(0);
                        currentClip.start();
                    }
                }
            } catch (Exception e) {
                handleSoundFailure(showErrorDialog,
                        "Ljudet kunde inte spelas. Vanligaste orsaken är att WAV-filen inte är PCM 16-bit.", e);
            }
        }, "alarm-thread").start();
    }

    private AudioInputStream createPlayableStream(AudioInputStream sourceStream) throws Exception {
        AudioFormat baseFormat = sourceStream.getFormat();

        boolean alreadyPlayable =
                AudioFormat.Encoding.PCM_SIGNED.equals(baseFormat.getEncoding()) &&
                baseFormat.getSampleSizeInBits() == 16;

        if (alreadyPlayable) {
            return sourceStream;
        }

        AudioFormat decodedFormat = new AudioFormat(
                AudioFormat.Encoding.PCM_SIGNED,
                baseFormat.getSampleRate(),
                16,
                baseFormat.getChannels(),
                baseFormat.getChannels() * 2,
                baseFormat.getSampleRate(),
                false
        );

        return AudioSystem.getAudioInputStream(decodedFormat, sourceStream);
    }

    private void handleSoundFailure(boolean showErrorDialog, String message, Exception e) {
        if (e != null) {
            e.printStackTrace();
        }

        if (showErrorDialog) {
            String extra = "";
            if (e != null) {
                extra = "\n\nTeknisk info: " + e.getClass().getSimpleName() +
                        (e.getMessage() != null ? " - " + e.getMessage() : "");
            }
            final String fullMessage = message + extra;

            SwingUtilities.invokeLater(() -> showError(fullMessage));
        } else {
            fallbackBeep();
        }
    }

    private void fallbackBeep() {
        try {
            for (int i = 0; i < 3; i++) {
                Toolkit.getDefaultToolkit().beep();
                Thread.sleep(350);
            }
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
    }

    private void stopCurrentClip() {
        try {
            if (currentClip != null) {
                if (currentClip.isRunning()) {
                    currentClip.stop();
                }
                if (currentClip.isOpen()) {
                    currentClip.close();
                }
            }
            currentClip = null;
        } catch (Exception ignored) {
        }
    }

    private BufferedImage loadBackgroundImage() {
        try (InputStream stream = openAssetStream("cat_background.png")) {
            if (stream != null) {
                return ImageIO.read(stream);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return null;
    }

    private InputStream openAssetStream(String fileName) throws IOException {
        InputStream resourceStream = getClass().getResourceAsStream("/" + fileName);
        if (resourceStream != null) {
            return resourceStream;
        }

        File file = findFile(fileName);
        if (file != null && file.exists()) {
            return Files.newInputStream(file.toPath());
        }

        return null;
    }

    private File findFile(String fileName) {
        File direct = new File(fileName);
        if (direct.exists()) {
            return direct;
        }

        File srcFile = new File("src", fileName);
        if (srcFile.exists()) {
            return srcFile;
        }

        File userDir = new File(System.getProperty("user.dir"));

        File[] candidates = new File[] {
                new File(userDir, fileName),
                new File(userDir, "src/" + fileName),
                new File(userDir, "../" + fileName),
                new File(userDir, "../src/" + fileName),
                new File(userDir, "../../" + fileName),
                new File(userDir, "../../src/" + fileName)
        };

        for (File file : candidates) {
            if (file.exists()) {
                return file;
            }
        }

        return null;
    }

    private Image createClockImage(int width, int height) {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = image.createGraphics();

        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        g2.setColor(new Color(248, 248, 248));
        g2.fillOval(6, 10, width - 12, height - 12);

        g2.setColor(new Color(35, 40, 50));
        g2.setStroke(new BasicStroke(2.3f));
        g2.drawOval(6, 10, width - 12, height - 12);

        g2.drawLine(width / 2, height / 2, width / 2, 16);
        g2.drawLine(width / 2, height / 2, width - 14, height / 2 + 3);

        g2.setColor(new Color(220, 90, 90));
        g2.fillOval(8, 2, 8, 8);
        g2.fillOval(width - 16, 2, 8, 8);

        g2.setColor(new Color(35, 40, 50));
        g2.drawLine(12, height - 2, 16, height - 8);
        g2.drawLine(width - 12, height - 2, width - 16, height - 8);

        g2.dispose();
        return image;
    }

    private class Reminder {
        private final String message;
        private final LocalDateTime triggerDateTime;
        private ScheduledFuture<?> future;
        private boolean done = false;

        public Reminder(String message, LocalDateTime triggerDateTime) {
            this.message = message;
            this.triggerDateTime = triggerDateTime;
        }

        @Override
        public String toString() {
            String status = done ? "Klar" : "Väntar";
            return status + "  •  " + message + "  •  " + triggerDateTime.format(displayDateTimeFormatter);
        }
    }

    private static class BackgroundPanel extends JPanel {
        private final BufferedImage backgroundImage;

        public BackgroundPanel(BufferedImage backgroundImage) {
            this.backgroundImage = backgroundImage;
            setOpaque(true);
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);

            Graphics2D g2 = (Graphics2D) g.create();

            if (backgroundImage != null) {
                g2.drawImage(backgroundImage, 0, 0, getWidth(), getHeight(), null);
                g2.setColor(new Color(0, 0, 0, 90));
                g2.fillRect(0, 0, getWidth(), getHeight());
            } else {
                GradientPaint gradient = new GradientPaint(
                        0, 0, new Color(42, 48, 58),
                        0, getHeight(), new Color(12, 16, 22)
                );
                g2.setPaint(gradient);
                g2.fillRect(0, 0, getWidth(), getHeight());
            }

            g2.dispose();
        }
    }

    private static class RoundedPanel extends JPanel {
        private final Color backgroundColor;
        private final int arc;

        public RoundedPanel(Color backgroundColor, int arc) {
            this.backgroundColor = backgroundColor;
            this.arc = arc;
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(backgroundColor);
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), arc, arc);
            g2.dispose();
            super.paintComponent(g);
        }
    }

    private static class ReminderRenderer extends DefaultListCellRenderer {
        @Override
        public Component getListCellRendererComponent(
                JList<?> list,
                Object value,
                int index,
                boolean isSelected,
                boolean cellHasFocus
        ) {
            JLabel label = (JLabel) super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);

            label.setBorder(new EmptyBorder(10, 12, 10, 12));
            label.setFont(new Font("SansSerif", Font.PLAIN, 15));

            if (isSelected) {
                label.setBackground(new Color(255, 255, 255, 190));
                label.setForeground(new Color(20, 24, 32));
            } else {
                label.setBackground(new Color(18, 25, 36, 165));
                label.setForeground(Color.WHITE);
            }

            label.setOpaque(true);
            return label;
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            ReminderApp app = new ReminderApp();
            app.setVisible(true);
        });
    }
}

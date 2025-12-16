import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import org.json.JSONObject;

public class CohereChatBot extends JFrame {

    private final JPanel messageList = new JPanel();
    private final JScrollPane scrollPane = new JScrollPane(messageList);
    private final PlaceholderTextField inputField =
            new PlaceholderTextField("Type a message...");
    private final JButton sendButton;
    private final JLabel typingLabel = new JLabel(" ");

    private final List<JSONObject> conversationHistory = new ArrayList<>();

    // <<< PUT YOUR REAL KEY HERE LOCALLY >>>
    private static final String COHERE_API_KEY = "JdIlhyujw6r5xsEjAXqvs8HsZTkpII04GbPw8wjy";
    private static final String COHERE_CHAT_URL = "https://api.cohere.ai/v1/chat";
    private static final String CURRENT_MODEL = "command-a-03-2025";

    // Use high‑resolution PNGs here (e.g., 256×256 or 512×512) to avoid blur.
    private static final String BOT_IMAGE_PATH  = "bot_avatar.png";   // robot avatar
    private static final String USER_IMAGE_PATH = "user_avatar.png";  // your avatar
    private static final String LOGO_IMAGE_PATH = "logo.png";         // app logo

    // Material-ish palette
    private static final Color BG = new Color(248, 244, 240);
    private static final Color CARD = new Color(255, 255, 255);
    private static final Color PRIMARY = new Color(98, 0, 238);
    private static final Color ACCENT = new Color(124, 77, 255);
    private static final Color USER_BUBBLE = new Color(225, 242, 255);
    private static final Color BOT_BUBBLE = new Color(250, 250, 255);
    private static final Color SUB_TEXT = new Color(120, 120, 130);

    public CohereChatBot() {
        super("Universal Chatbot - Material UI");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(980, 720);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout());

        // Optional: avoid extra UI scaling blur on some setups
        // System.setProperty("sun.java2d.uiScale", "1.0");

        // window icon from logo.png (if available)
        try {
            setIconImage(new ImageIcon(LOGO_IMAGE_PATH).getImage());
        } catch (Exception ignored) {}

        sendButton = new RoundedButton("Send", USER_BUBBLE, Color.BLACK);
        sendButton.setFont(new Font("Inter", Font.BOLD, 14));
        sendButton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        sendButton.setMargin(new Insets(10, 18, 10, 18));
        sendButton.setPreferredSize(new Dimension(88, 40));
        sendButton.addActionListener(e -> sendMessage());

        typingLabel.setFont(new Font("Inter", Font.ITALIC, 13));
        typingLabel.setForeground(SUB_TEXT);
        typingLabel.setHorizontalAlignment(SwingConstants.LEFT);

        initUI();
    }

    private void initUI() {
        getContentPane().setBackground(BG);
        add(createTopPanel(), BorderLayout.NORTH);
        add(createCenterPanel(), BorderLayout.CENTER);
        add(createBottomPanel(), BorderLayout.SOUTH);
    }

    // ---------- TOP BAR ----------

    private JPanel createTopPanel() {
        JPanel topPanel = new JPanel(new BorderLayout());
        topPanel.setOpaque(false);
        topPanel.setBorder(new EmptyBorder(32, 26, 12, 26)); // even more top padding

        // CENTERED HEADER: [ logo ][ title ]
        JPanel headerRow = new JPanel(new FlowLayout(FlowLayout.CENTER, 18, 0));
        headerRow.setOpaque(false);

        JLabel logoIcon = createLogoLabel(); // even bigger circular logo

        JLabel title = new JLabel(
                "<html><span style='font-family:Inter; font-weight:700; font-size:26pt;'>Universal Chatbot</span>"
                        + "<br><span style='font-family:Inter; font-weight:400; font-size:14pt; color:#777777;'>Hi! How can I assist you today?</span></html>");
        title.setHorizontalAlignment(SwingConstants.CENTER);

        headerRow.add(logoIcon);
        headerRow.add(title);

        topPanel.add(headerRow, BorderLayout.CENTER);
        return topPanel;
    }

    // EVEN BIGGER CIRCULAR LOGO: use circular image if available, else purple circle fallback
    private JLabel createLogoLabel() {
        try {
            int size = 60; // even bigger logo size
            ImageIcon circularIcon = createCircularImageIcon(LOGO_IMAGE_PATH, size);
            if (circularIcon == null) throw new RuntimeException("Image not found");

            JLabel label = new JLabel(circularIcon);
            label.setPreferredSize(new Dimension(size, size));
            label.setOpaque(false);
            return label;

        } catch (Exception ex) {
            System.out.println("Failed to load logo from " + LOGO_IMAGE_PATH + " -> " + ex.getMessage());

            // Fallback: purple circle with "UB"
            JLabel fallback = new JLabel("UB", SwingConstants.CENTER) {
                @Override
                protected void paintComponent(Graphics g) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                            RenderingHints.VALUE_ANTIALIAS_ON);
                    g2.setColor(ACCENT);
                    g2.fillOval(0, 0, getWidth(), getHeight());
                    g2.setColor(Color.WHITE);
                    g2.setFont(new Font("Inter", Font.BOLD, 22)); // bigger fallback text
                    FontMetrics fm = g2.getFontMetrics();
                    int tx = (getWidth() - fm.stringWidth(getText())) / 2;
                    int ty = (getHeight() + fm.getAscent() - fm.getDescent()) / 2;
                    g2.drawString(getText(), tx, ty);
                    g2.dispose();
                }
            };
            fallback.setPreferredSize(new Dimension(60, 60)); // match even bigger logo size
            fallback.setOpaque(false);
            return fallback;
        }
    }

    // ---------- CENTER (chips + chat) ----------

    private JPanel createCenterPanel() {
        JPanel centerPanel = new JPanel(new BorderLayout());
        centerPanel.setOpaque(false);
        centerPanel.setBorder(new EmptyBorder(4, 26, 8, 26));

        // quick action chips
        JPanel categoriesPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 6));
        categoriesPanel.setOpaque(false);
        String[] categories = {
                "Explain Java", "Code review", "Debug help", "System design",
                "AR/VR ideas", "Full-stack tips", "Chatbot tutorial", "Clear chat"
        };
        for (String txt : categories) {
            JButton chip = new JButton(txt);
            chip.setFont(new Font("Inter", Font.PLAIN, 13));
            chip.setBackground(Color.WHITE);
            chip.setBorder(BorderFactory.createEmptyBorder(6, 16, 6, 16));
            chip.setFocusPainted(false);
            chip.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            chip.setPreferredSize(new Dimension(150, 34));
            chip.addActionListener(e -> {
                if ("Clear chat".equals(txt)) {
                    messageList.removeAll();
                    conversationHistory.clear();
                    messageList.revalidate();
                    messageList.repaint();
                } else {
                    inputField.setText(txt + " ");
                    inputField.requestFocusInWindow();
                }
            });
            categoriesPanel.add(chip);
        }

        // chat area
        messageList.setLayout(new BoxLayout(messageList, BoxLayout.Y_AXIS));
        messageList.setBackground(BG);
        messageList.setOpaque(true);
        messageList.setBorder(new EmptyBorder(12, 12, 12, 12));

        scrollPane.setBorder(null);
        scrollPane.setOpaque(false);
        scrollPane.getViewport().setOpaque(false);
        scrollPane.getVerticalScrollBar().setUnitIncrement(16);

        // material card wrapper for chat
        JPanel card = new JPanel(new BorderLayout());
        card.setBackground(CARD);
        card.setBorder(new EmptyBorder(14, 14, 14, 14));
        card.setOpaque(true);
        card.add(scrollPane, BorderLayout.CENTER);

        centerPanel.add(categoriesPanel, BorderLayout.NORTH);
        centerPanel.add(card, BorderLayout.CENTER);
        return centerPanel;
    }

    // ---------- BOTTOM INPUT BAR ----------

    private JPanel createBottomPanel() {
        JPanel bottomPanel = new JPanel(new BorderLayout());
        bottomPanel.setOpaque(false);
        bottomPanel.setBorder(new EmptyBorder(10, 26, 20, 26));

        // typing label
        JPanel typingRow = new JPanel(new BorderLayout());
        typingRow.setOpaque(false);
        typingRow.add(typingLabel, BorderLayout.WEST);
        bottomPanel.add(typingRow, BorderLayout.NORTH);

        // rounded card with input + send
        JPanel inputCard = new JPanel(new BorderLayout(12, 0)) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON);
                int arc = 18;
                g2.setColor(CARD);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), arc, arc);
                g2.setColor(new Color(0, 0, 0, 15));
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, arc, arc);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        inputCard.setOpaque(false);
        inputCard.setBorder(new EmptyBorder(8, 12, 8, 12));
        inputCard.setPreferredSize(new Dimension(800, 64));

        JLabel iconLabel = new JLabel("\uD83D\uDD0D");
        iconLabel.setFont(new Font("Segoe UI Emoji", Font.PLAIN, 20));
        iconLabel.setForeground(new Color(140, 140, 150));
        iconLabel.setBorder(new EmptyBorder(4, 4, 4, 8));
        inputCard.add(iconLabel, BorderLayout.WEST);

        inputField.setFont(new Font("Inter", Font.PLAIN, 14));
        inputField.setBorder(null);
        inputField.setOpaque(false);
        inputField.addActionListener(e -> sendMessage());
        inputCard.add(inputField, BorderLayout.CENTER);

        JPanel sendWrap = new JPanel(new GridBagLayout());
        sendWrap.setOpaque(false);
        sendWrap.add(sendButton);
        inputCard.add(sendWrap, BorderLayout.EAST);

        bottomPanel.add(inputCard, BorderLayout.CENTER);
        return bottomPanel;
    }

    // ---------- SEND / API ----------

    private void sendMessage() {
        String text = inputField.getText().trim();
        if (text.isEmpty()) return;

        addMessageBubble("You", text, USER_BUBBLE, FlowLayout.RIGHT);
        inputField.setText("");
        typingLabel.setText("UB is typing...");

        SwingWorker<String, Void> worker = new SwingWorker<>() {
            @Override
            protected String doInBackground() {
                try {
                    if (COHERE_API_KEY == null || COHERE_API_KEY.isEmpty() ||
                            COHERE_API_KEY.equals("YOUR_COHERE_API_KEY")) {
                        return "Set your Cohere API key in COHERE_API_KEY to get live responses.";
                    }
                    return callCohereAPI(text);
                } catch (Exception e) {
                    return "Error: " + e.getMessage();
                }
            }

            @Override
            protected void done() {
                try {
                    String reply = get();
                    addMessageBubble("Cohere", reply, BOT_BUBBLE, FlowLayout.LEFT);
                } catch (Exception e) {
                    addMessageBubble("Bot", "Failed to get response.", BOT_BUBBLE, FlowLayout.LEFT);
                }
                typingLabel.setText(" ");
            }
        };
        worker.execute();
    }

    private String callCohereAPI(String userMessage) throws Exception {
        JSONObject request = new JSONObject();
        request.put("model", CURRENT_MODEL);
        request.put("message", userMessage);
        request.put("temperature", 0.3);
        request.put("max_tokens", 800);

        URL url = new URL(COHERE_CHAT_URL);
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setRequestMethod("POST");
        conn.setRequestProperty("Content-Type", "application/json");
        conn.setRequestProperty("Authorization", "Bearer " + COHERE_API_KEY);
        conn.setDoOutput(true);
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(30000);

        try (OutputStream os = conn.getOutputStream()) {
            byte[] input = request.toString().getBytes(StandardCharsets.UTF_8);
            os.write(input, 0, input.length);
        }

        int responseCode = conn.getResponseCode();
        InputStream stream =
                (responseCode >= 200 && responseCode < 300) ? conn.getInputStream() : conn.getErrorStream();

        try (BufferedReader br = new BufferedReader(
                new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            StringBuilder response = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) {
                response.append(line.trim());
            }
            JSONObject json = new JSONObject(response.toString());
            if (json.has("text")) return json.getString("text").trim();
            if (json.has("message")) return json.getString("message").trim();
            return response.toString();
        }
    }

    // ---------- MESSAGE BUBBLES ----------

    private void addMessageBubble(String sender, String text, Color bg, int flowAlign) {
        boolean isUser = sender.equals("You");

        JPanel wrapper = new JPanel(new FlowLayout(
                flowAlign == FlowLayout.LEFT ? FlowLayout.LEFT : FlowLayout.RIGHT,
                10, 6));
        wrapper.setOpaque(false);

        JLabel avatar = isUser
                ? createUserAvatarLabel()
                : createBotAvatarLabel();

        // Compute a dynamic maxWidth from viewport if available, else fallback
        int viewportWidth = scrollPane.getViewport().getWidth();
        int calculatedMax = (viewportWidth > 0) ? Math.max(220, (int)(viewportWidth * 0.6)) : 420;
        int maxWidth = calculatedMax;

        AutoResizeTextArea message = new AutoResizeTextArea(text, maxWidth);
        message.setFont(new Font("Inter", Font.PLAIN, 14));
        message.setEditable(false);
        message.setLineWrap(true);
        message.setWrapStyleWord(true);
        message.setOpaque(false);
        message.setAlignmentX(Component.LEFT_ALIGNMENT);

        // Ensure layout uses the preferred (compact) size and won't stretch it
        Dimension preferred = message.getPreferredSize();
        message.setPreferredSize(preferred);
        message.setMaximumSize(preferred);

        // Use a FlowLayout in colorLayer so message keeps its own width
        JPanel colorLayer = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0)) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON);
                int arc = 14;
                g2.setColor(new Color(0, 0, 0, 10));
                g2.fillRoundRect(2, 2, getWidth() - 4, getHeight() - 4, arc, arc);
                g2.setColor(bg);
                g2.fillRoundRect(0, 0, getWidth() - 4, getHeight() - 6, arc, arc);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        colorLayer.setOpaque(false);
        colorLayer.setBorder(new EmptyBorder(8, 10, 8, 10));
        colorLayer.add(message);

        JPanel bubble = new JPanel(new BorderLayout());
        bubble.setOpaque(false);
        bubble.add(colorLayer, BorderLayout.CENTER);
        bubble.setMaximumSize(new Dimension(maxWidth + 24, Integer.MAX_VALUE));

        JPanel row = new JPanel();
        row.setOpaque(false);
        row.setLayout(new BoxLayout(row, BoxLayout.X_AXIS));

        if (flowAlign == FlowLayout.LEFT) {
            row.add(avatar);
            row.add(Box.createHorizontalStrut(10));
            row.add(bubble);
            row.add(Box.createHorizontalGlue());
        } else {
            row.add(Box.createHorizontalGlue());
            row.add(bubble);
            row.add(Box.createHorizontalStrut(10));
            row.add(avatar);
        }

        wrapper.add(row);
        messageList.add(wrapper);
        messageList.add(Box.createVerticalStrut(6));
        messageList.revalidate();
        messageList.repaint();

        // ensure scroll moves to bottom after layout updates
        scrollToBottom();
    }

    // ---------- AVATAR HELPERS ----------

    private JLabel createUserAvatarLabel() {
        JLabel label = loadImageAvatar(USER_IMAGE_PATH, 46, 46);
        if (label != null) return label;
        return createCircleAvatar("Y", true);
    }

    private JLabel createBotAvatarLabel() {
        JLabel label = loadImageAvatar(BOT_IMAGE_PATH, 46, 46);
        if (label != null) return label;
        return createCircleAvatar("C", false);
    }

    // Create circular ImageIcon from image file (high‑quality scaling)
    private ImageIcon createCircularImageIcon(String path, int size) throws IOException {
        BufferedImage original = ImageIO.read(new File(path));
        if (original == null) throw new IOException("Image not found: " + path);

        BufferedImage scaled = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = scaled.createGraphics();

        // High‑quality scaling hints
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g2.setRenderingHint(RenderingHints.KEY_ALPHA_INTERPOLATION, RenderingHints.VALUE_ALPHA_INTERPOLATION_QUALITY);

        Ellipse2D.Double clip = new Ellipse2D.Double(0, 0, size, size);
        g2.setClip(clip);

        // Draw the image scaled into the circle
        g2.drawImage(original, 0, 0, size, size, null);
        g2.dispose();

        return new ImageIcon(scaled);
    }

    // Load avatar as circular image label
    private JLabel loadImageAvatar(String path, int w, int h) {
        try {
            int size = Math.min(w, h);
            ImageIcon circularIcon = createCircularImageIcon(path, size);
            if (circularIcon == null) throw new RuntimeException("Image not found: " + path);

            JLabel label = new JLabel(circularIcon);
            label.setPreferredSize(new Dimension(size, size));
            label.setOpaque(false);
            return label;
        } catch (Exception ex) {
            System.out.println("Failed to load avatar from " + path + " -> " + ex.getMessage());
            return null;
        }
    }

    private JLabel createCircleAvatar(String text, boolean isUser) {
        JLabel avatar = new JLabel(text, SwingConstants.CENTER) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON);
                Color fill = isUser ? ACCENT : new Color(200, 200, 210);
                g2.setColor(fill);
                g2.fillOval(0, 0, getWidth(), getHeight());
                g2.setColor(Color.WHITE);
                g2.setFont(new Font("Inter", Font.BOLD, 13));
                FontMetrics fm = g2.getFontMetrics();
                int tx = (getWidth() - fm.stringWidth(getText())) / 2;
                int ty = (getHeight() + fm.getAscent() - fm.getDescent()) / 2;
                g2.drawString(getText(), tx, ty);
                g2.dispose();
            }
        };
        avatar.setPreferredSize(new Dimension(40, 40));
        avatar.setOpaque(false);
        return avatar;
    }

    private void scrollToBottom() {
        SwingUtilities.invokeLater(() -> {
            JScrollBar bar = scrollPane.getVerticalScrollBar();
            bar.setValue(bar.getMaximum());
        });
    }

    // ---------- Helper classes ----------

    static class RoundedBorder extends javax.swing.border.AbstractBorder {
        private final int radius;
        private final Color color;
        RoundedBorder(int radius, Color color) {
            this.radius = radius;
            this.color = color;
        }
        @Override
        public void paintBorder(Component c, Graphics g, int x, int y,
                                int width, int height) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(color);
            g2.drawRoundRect(x, y, width - 1, height - 1, radius, radius);
            g2.dispose();
        }
    }

    static class PlaceholderTextField extends JTextField {
        private final String placeholder;
        public PlaceholderTextField(String placeholder) {
            this.placeholder = placeholder;
            setOpaque(false);
            setColumns(1);
            setBorder(null);
            setMargin(new Insets(6, 6, 6, 6));
        }
        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (getText().isEmpty() && !isFocusOwner()) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setFont(getFont().deriveFont(Font.ITALIC,
                        getFont().getSize()));
                g2.setColor(new Color(165, 165, 175));
                FontMetrics fm = g2.getFontMetrics();
                int x = 2;
                int y = (getHeight() + fm.getAscent()) / 2 - 2;
                g2.drawString(placeholder, x, y);
                g2.dispose();
            }
        }
    }

    static class RoundedButton extends JButton {
        private final Color bgColor;
        private final Color fgColor;

        public RoundedButton(String text, Color bg, Color fg) {
            super(text);
            this.bgColor = bg;
            this.fgColor = fg;
            setContentAreaFilled(false);
            setFocusPainted(false);
            setBorderPainted(false);
            setForeground(fgColor);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                    RenderingHints.VALUE_ANTIALIAS_ON);
            int arc = 18;
            g2.setColor(bgColor);
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), arc, arc);
            g2.setColor(fgColor);
            g2.setFont(getFont());
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(getText(),
                    (getWidth() - fm.stringWidth(getText())) / 2,
                    (getHeight() + fm.getAscent() - fm.getDescent()) / 2);
            g2.dispose();
        }
    }

    /**
     * AutoResizeTextArea ensures single-line messages stay compact while
     * long / wrapped messages use maxWidth and compute the correct height.
     */
    static class AutoResizeTextArea extends JTextArea {
        private final int maxWidth;
        private final int minWidth;
        private final int horizontalPadding;

        public AutoResizeTextArea(String text, int maxWidth) {
            super(text);
            this.maxWidth = maxWidth;
            this.minWidth = 48;         // minimum visible bubble width (tweak if needed)
            this.horizontalPadding = 24; // left+right padding to include in measurement
            setLineWrap(true);
            setWrapStyleWord(true);
            setOpaque(false);
        }

        @Override
        public Dimension getPreferredSize() {
            String txt = getText();
            FontMetrics fm = getFontMetrics(getFont());

            // Determine if we should force wrapping (contains newline or too wide)
            boolean containsNewline = txt.contains("\n");
            int textPixelWidth = fm.stringWidth(txt);
            boolean wouldExceed = (textPixelWidth + horizontalPadding) > maxWidth;

            if (containsNewline || wouldExceed) {
                // Use temporary JTextArea sized to maxWidth to calculate wrapped height
                JTextArea tmp = new JTextArea(txt);
                tmp.setFont(getFont());
                tmp.setLineWrap(true);
                tmp.setWrapStyleWord(true);
                tmp.setSize(maxWidth, Short.MAX_VALUE);
                Dimension d = tmp.getPreferredSize();
                int width = Math.min(d.width, maxWidth);
                int height = d.height + 8; // small vertical padding
                return new Dimension(width, height);
            } else {
                // single-line compact width
                int w = Math.max(minWidth, textPixelWidth + horizontalPadding);
                int h = fm.getHeight() + 8;
                return new Dimension(w, h);
            }
        }

        @Override
        public Dimension getMaximumSize() {
            Dimension p = getPreferredSize();
            return new Dimension(p.width, p.height);
        }
    }

    public static void main(String[] args) {
        // Optional: you can also place the uiScale property here before any UI is created
        // System.setProperty("sun.java2d.uiScale", "1.0");

        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(
                        UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ignored) {}
            new CohereChatBot().setVisible(true);
        });
    }
}

import javax.swing.*;
import javax.swing.border.CompoundBorder;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/**
 * TitleScreen class
 * Old-west "WANTED" poster opening screen with heading, mugshot, title,
 * reward line, Start button, description and controls list.
 * Uses GridBagLayout for reliable horizontal centering.
 *
 * @author Amaris Gorlick, Qwen3
 * @version December 12, 2025
 */

class TitleScreen extends JPanel {

    // --- Poster copy -------------------------------------------------------
    private static final String HEADING = "WANTED";
    private static final String TITLE_TEXT = "Catch the South Hall Smoker";
    private static final String REWARD_LABEL = "REWARD";
    private static final String REWARD_AMOUNT = "$5,000";
    private static final String DEAD_OR_ALIVE = "DEAD OR ALIVE";

    // Blurb shown under the Start button and the controls list shown under it.
    private static final String DESCRIPTION =
            "Catch the culprit before time runs out and he escapes amidst the "
            + "chaos of the fire alarm! Watch out for frantic students.";
    private static final String CONTROLS_HEADING = "CONTROLS";
    // Each entry is a "key  -  what it does" pair, rendered as one line.
    private static final String[][] CONTROLS = {
            {"WASD", "Move the RA"},
            {"Q", "Skip to the next level"},
    };

    // --- Colours (old-west paper + ink) ------------------------------------
    // Dark wood backdrop so the lighter paper card reads as a pinned poster.
    private static final Color BACKDROP = Color.decode("#241610");
    private static final Color PAPER = Color.decode("#E8D5A9");
    private static final Color INK = Color.decode("#3A2412");
    private static final Color INK_SOFT = new Color(0x3A, 0x24, 0x12, 170);

    // Culprit portrait reused from in-game sprite art.
    private static final String MUGSHOT_PATH = "Culprit.png";

    private static final String POSTER_FONT = Font.SERIF;

    // --- Card geometry -----------------------------------------------------
    // Wrapped HTML blocks are sized to CONTENT_WIDTH so long text wraps cleanly.
    private static final int CARD_WIDTH = 480;
    private static final int CARD_PADDING_X = 48;
    private static final int CONTENT_WIDTH = CARD_WIDTH - 2 * CARD_PADDING_X;

    // The interactive element; description/controls are static text.
    private JButton startButton;

    public TitleScreen() {
        // Centre the poster card on the dark backdrop.
        super(new GridBagLayout());
        setBackground(BACKDROP);
        setOpaque(true);

        add(buildPosterCard(), new GridBagConstraints());
    }

    /*
     * Builds the paper card: a centred column with heading, mugshot, title,
     * reward, Start button, description and controls. Double-rule poster border.
     */
    private JComponent buildPosterCard() {
        JPanel poster = new JPanel(new GridBagLayout()) {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                        RenderingHints.VALUE_ANTIALIAS_ON);
                int w = getWidth();
                int h = getHeight();
                // Outer ink border, then an inner rule, like a printed poster frame.
                g2.setColor(INK);
                g2.setStroke(new BasicStroke(4f));
                g2.drawRect(2, 2, w - 5, h - 5);
                g2.setStroke(new BasicStroke(1.5f));
                g2.drawRect(10, 10, w - 21, h - 21);
                g2.dispose();
            }
        };
        poster.setOpaque(true);
        poster.setBackground(PAPER);
        poster.setBorder(BorderFactory.createEmptyBorder(
                30, CARD_PADDING_X, 34, CARD_PADDING_X));

        int[] row = {0}; // mutable row counter passed to addRow

        addRow(poster, row, centeredLabel(HEADING,
                new Font(POSTER_FONT, Font.BOLD, 60), INK));
        addRow(poster, row, divider(), 10, 18);

        JComponent mugshot = buildMugshot();
        if (mugshot != null) {
            addRow(poster, row, mugshot);
            addRow(poster, row, centeredLabel(DEAD_OR_ALIVE,
                    new Font(POSTER_FONT, Font.ITALIC, 18), INK_SOFT), 6, 16);
        }

        addRow(poster, row, wrappedLabel(TITLE_TEXT.toUpperCase(),
                new Font(POSTER_FONT, Font.BOLD, 26), INK));
        addRow(poster, row, buildRewardLine(), 14, 24);

        addRow(poster, row, buildStartButton(), 0, 20);
        addRow(poster, row, wrappedLabel(DESCRIPTION,
                new Font(POSTER_FONT, Font.PLAIN, 16), INK), 0, 20);
        addRow(poster, row, buildControls());

        return poster;
    }

    /*
     * Adds a component to the next centred row of the poster. top/bottom pad it.
     */
    private void addRow(JPanel poster, int[] row, JComponent c) {
        addRow(poster, row, c, 0, 0);
    }

    private void addRow(JPanel poster, int[] row, JComponent c, int top, int bottom) {
        GridBagConstraints gc = new GridBagConstraints();
        gc.gridx = 0;
        gc.gridy = row[0]++;
        gc.weightx = 1;
        gc.anchor = GridBagConstraints.CENTER;
        gc.insets = new Insets(top, 0, bottom, 0);
        poster.add(c, gc);
    }

    /*
     * Loads and frames the culprit portrait; null if the image is missing.
     */
    private JComponent buildMugshot() {
        BufferedImage img;
        try {
            img = ImageIO.read(new File(MUGSHOT_PATH));
        } catch (Exception e) {
            return null;
        }
        if (img == null) {
            return null;
        }
        final BufferedImage portrait = img;
        final int size = 135;
        // Upscale the small pixel-art nearest-neighbour so it stays crisp.
        JLabel photo = new JLabel() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                        RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
                g2.drawImage(portrait, 0, 0, size, size, null);
                g2.dispose();
            }
        };
        Dimension box = new Dimension(size, size);
        photo.setPreferredSize(box);
        photo.setMinimumSize(box);
        photo.setMaximumSize(box);

        // Ink frame + a small mat around the portrait.
        JPanel frame = new JPanel(new GridBagLayout());
        frame.setOpaque(false);
        frame.setBorder(new CompoundBorder(
                BorderFactory.createLineBorder(INK, 2),
                BorderFactory.createEmptyBorder(8, 8, 8, 8)));
        frame.add(photo, new GridBagConstraints());
        return frame;
    }

    // The "REWARD  $5,000" line: small caption next to a large amount.
    private JComponent buildRewardLine() {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.CENTER, 16, 0));
        row.setOpaque(false);

        JLabel caption = new JLabel(REWARD_LABEL);
        caption.setFont(new Font(POSTER_FONT, Font.BOLD, 20));
        caption.setForeground(INK);

        JLabel amount = new JLabel(REWARD_AMOUNT);
        amount.setFont(new Font(POSTER_FONT, Font.BOLD, 40));
        amount.setForeground(INK);

        row.add(caption);
        row.add(amount);
        return row;
    }

    // Builds the Start button (no click listener attached yet, per scope).
    private JComponent buildStartButton() {
        startButton = new JButton("Start");
        startButton.setFont(new Font(POSTER_FONT, Font.BOLD, 22));
        startButton.setForeground(PAPER);
        startButton.setBackground(INK);
        startButton.setFocusPainted(false);
        Dimension bs = new Dimension(220, 50);
        startButton.setPreferredSize(bs);
        startButton.setMaximumSize(bs);
        startButton.setMinimumSize(bs);
        return startButton;
    }

    /*
     * "CONTROLS" heading + one centred "KEY - description" line per control.
     */
    private JComponent buildControls() {
        JPanel block = new JPanel(new GridBagLayout());
        block.setOpaque(false);

        final Font ctrlFont = new Font(POSTER_FONT, Font.PLAIN, 16);
        final Font headingFont = new Font(POSTER_FONT, Font.BOLD, 16);

        JLabel heading = new JLabel(CONTROLS_HEADING);
        heading.setFont(headingFont);
        heading.setForeground(INK);
        GridBagConstraints hg = new GridBagConstraints();
        hg.gridx = 0;
        hg.gridy = 0;
        hg.anchor = GridBagConstraints.CENTER;
        hg.insets = new Insets(0, 0, 8, 0);
        block.add(heading, hg);

        int r = 1;
        for (String[] ctrl : CONTROLS) {
            JLabel line = new JLabel("<html><div style='width:" + CONTENT_WIDTH
                    + "px;text-align:center;'><b>" + ctrl[0]
                    + "</b>&nbsp;-&nbsp;" + ctrl[1] + "</div></html>");
            line.setFont(ctrlFont);
            line.setForeground(INK);
            line.setHorizontalAlignment(SwingConstants.CENTER);
            GridBagConstraints lg = new GridBagConstraints();
            lg.gridx = 0;
            lg.gridy = r++;
            lg.anchor = GridBagConstraints.CENTER;
            lg.insets = new Insets(0, 0, 4, 0);
            block.add(line, lg);
        }
        return block;
    }

    // A centred single-line label for the vertical poster column.
    private JLabel centeredLabel(String text, Font font, Color color) {
        JLabel label = new JLabel(text, SwingConstants.CENTER);
        label.setFont(font);
        label.setForeground(color);
        return label;
    }

    /*
     * A centred label that soft-wraps to CONTENT_WIDTH (for title/blurb).
     */
    private JLabel wrappedLabel(String text, Font font, Color color) {
        JLabel label = new JLabel("<html><div style='width:" + CONTENT_WIDTH
                + "px;text-align:center;'>" + text + "</div></html>");
        label.setFont(font);
        label.setForeground(color);
        label.setHorizontalAlignment(SwingConstants.CENTER);
        return label;
    }

    // A thin horizontal ink rule, used under the WANTED heading.
    private JComponent divider() {
        JPanel line = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setColor(INK);
                g2.fillRect(0, getHeight() / 2, getWidth(), 2);
                g2.dispose();
            }
        };
        line.setOpaque(false);
        line.setPreferredSize(new Dimension(CONTENT_WIDTH, 3));
        return line;
    }

    // --- Accessors for the controller to wire behaviour later --------------
    public JButton getStartButton() {
        return startButton;
    }
}

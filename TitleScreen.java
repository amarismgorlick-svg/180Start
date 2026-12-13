import javax.swing.*;
import javax.swing.border.CompoundBorder;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/**
 * TitleScreen class
 * The opening screen shown before the game level. Styled as an old-west
 * "WANTED" poster: a centred aged-paper card with a WANTED heading, the
 * culprit's mugshot, the game title, a $5,000 reward line, a Start button,
 * a short description and an explained controls list.
 *
 * The Start button is created and exposed via getStartButton(), but
 * intentionally has NO listener attached yet, per the current scope (visual
 * screen only). A later step will wire Start to the game level.
 *
 * Layout note: the poster uses GridBagLayout with a single centred column so
 * every row is reliably horizontally centred regardless of how wide its
 * contents are (BoxLayout + alignmentX left inconsistent gaps here).
 *
 * @author Amaris Gorlick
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

    // The culprit portrait file, reused from the in-game sprite art so the
    // poster mugshot matches the sprite the player actually chases.
    private static final String MUGSHOT_PATH = "Culprit.png";

    // Serif typefaces give the heading and reward the hand-set poster feel.
    private static final String POSTER_FONT = Font.SERIF;

    // --- Card geometry -----------------------------------------------------
    // Outer card width, the horizontal padding inside it, and the resulting
    // content width. The wrapped HTML blocks are sized to CONTENT_WIDTH so long
    // text wraps cleanly and never spills past the paper edge.
    private static final int CARD_WIDTH = 480;
    private static final int CARD_PADDING_X = 48;
    private static final int CONTENT_WIDTH = CARD_WIDTH - 2 * CARD_PADDING_X;

    // The interactive element. Start is a genuine button (no listener attached
    // yet); the description and controls are static text.
    private JButton startButton;

    public TitleScreen() {
        // Centre the poster card on the dark backdrop.
        super(new GridBagLayout());
        setBackground(BACKDROP);
        setOpaque(true);

        add(buildPosterCard(), new GridBagConstraints());
    }

    /*
     * Builds the paper card itself: a bordered panel laid out as one centred
     * column with the heading, divider, mugshot, title, reward, Start button,
     * description and controls. Custom-painted for the double-rule poster border.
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
     * Adds a single component to the next centred row of the poster's column.
     * The component is anchored at the horizontal centre so it is always
     * perfectly centred regardless of its preferred width. top/bottom pad the
     * row vertically.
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
     * Loads the culprit sprite art and frames it like a small portrait card.
     * Returns null if the image is missing so the poster still renders without it.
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
        final int size = 150;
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
     * The "CONTROLS" sub-heading followed by one line per control. Every row of
     * the block is horizontally centred so it lines up with the rest of the
     * poster column. Each control is rendered as a single line ("KEY - what it
     * does") in one consistent font size, which both centres it cleanly and
     * removes the uneven letter spacing the old two-column key/description
     * layout produced (short keys like "Q" left a wide gap before the dash).
     */
    private JComponent buildControls() {
        // One centred column; every row uses CENTER so the text stays aligned
        // with the heading above and the rest of the poster.
        JPanel block = new JPanel(new GridBagLayout());
        block.setOpaque(false);

        // Keep all control text the same size, matching the description blurb.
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
            // Single centred line: bold key, normal separator and description,
            // all in one label so the size is uniform and spacing is natural.
            JLabel line = new JLabel("<html><b>" + ctrl[0]
                    + "</b>&nbsp;-&nbsp;" + ctrl[1] + "</html>");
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
     * A centred label whose text soft-wraps to the card's inner content width.
     * Used for the title and the blurb so longer strings never overflow the paper.
     * The fixed pixel width is set so preferred size (and thus the row) is stable.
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

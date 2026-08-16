import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.event.ActionListener;
import java.awt.event.KeyEvent;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Random;

import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JScrollBar;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;

/**
 * MenuApp.java
 *
 * A Swing GUI with a menu bar containing four options:
 *   1. Print Date/Time  -> prints the current date and time into the text box
 *   2. Save to Log      -> writes the text box contents to "log.txt"
 *   3. Green Background -> changes the background to a random green hue (the same
 *                          hue is reused for the rest of the program run)
 *   4. Exit             -> closes the application
 *
 * PORTFOLIO REVISION NOTES
 * ------------------------
 *   1. The four anonymous inner classes have been replaced by lambda expressions that
 *      each call one named method. The original constructor held every menu item's
 *      behavior inline, so the file had to be read top to bottom to find out what any
 *      one option did; the behavior now has names.
 *   2. The constructor was split into buildTextArea() and buildMenuBar().
 *   3. SimpleDateFormat and Date were replaced with java.time.LocalDateTime and
 *      DateTimeFormatter. SimpleDateFormat is mutable and not thread-safe, and the
 *      java.time classes have been the recommended API since Java 8.
 *   4. FileWriter was replaced with Files.newBufferedWriter and an explicit UTF-8
 *      charset, so the log is written the same way on every machine rather than
 *      following whatever default encoding the platform happens to use.
 *   5. A single Random instance is now a field. The original constructed a new Random
 *      inside the color method, which is wasteful and a common source of repeated
 *      values when a method is called in quick succession.
 *   6. The hue, saturation, brightness, and window-size literals became named constants.
 *   7. The background color is applied by walking the component tree from the content
 *      pane down, rather than by naming each affected component one at a time. See
 *      applyGreenBackground() and paintBackground() for why the nesting matters.
 *
 * @author Erin Steen
 */
public class MenuApp extends JFrame {

    private static final long serialVersionUID = 1L;

    // ----- Window -----
    private static final int WINDOW_WIDTH = 600;
    private static final int WINDOW_HEIGHT = 400;

    // ----- Log file -----
    private static final Path LOG_FILE = Path.of("log.txt");

    // ----- Date format -----
    private static final DateTimeFormatter TIMESTAMP_FORMAT =
            DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy  h:mm:ss a");

    // ----- Green hue bounds, expressed on the HSB 0.0-1.0 scale -----
    // Hue 0.25-0.42 is roughly 90-150 degrees on the color wheel, the green band.
    private static final float MIN_HUE = 0.25f;
    private static final float MAX_HUE = 0.42f;
    private static final float MIN_SATURATION = 0.6f;
    private static final float MAX_SATURATION = 1.0f;
    private static final float MIN_BRIGHTNESS = 0.7f;
    private static final float MAX_BRIGHTNESS = 1.0f;

    private final Random random = new Random();

    private JTextArea textArea;

    /** Holds the one random green generated for this run; null until first requested. */
    private Color randomGreenHue;

    public MenuApp() {
        super("Menu App");

        buildTextArea();
        buildMenuBar();

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(WINDOW_WIDTH, WINDOW_HEIGHT);
        setLocationRelativeTo(null);
    }

    // ----- Interface construction -----

    /** Creates the scrollable text area that fills the window. */
    private void buildTextArea() {
        textArea = new JTextArea();
        textArea.setLineWrap(true);
        textArea.setWrapStyleWord(true);

        // The scroll pane needs no field: the background logic reaches it by walking
        // the component tree rather than by holding a reference to it.
        JScrollPane scrollPane = new JScrollPane(textArea);
        add(scrollPane, BorderLayout.CENTER);
    }

    /** Creates the menu bar and points each item at the method that handles it. */
    private void buildMenuBar() {
        JMenu menu = new JMenu("Options");
        menu.setMnemonic(KeyEvent.VK_O);

        menu.add(createMenuItem("Print Date/Time", KeyEvent.VK_P, e -> printDateTime()));
        menu.add(createMenuItem("Save to Log", KeyEvent.VK_S, e -> saveToLog()));
        menu.add(createMenuItem("Green Background", KeyEvent.VK_G, e -> applyGreenBackground()));
        menu.addSeparator();
        menu.add(createMenuItem("Exit", KeyEvent.VK_X, e -> System.exit(0)));

        JMenuBar menuBar = new JMenuBar();
        menuBar.add(menu);
        setJMenuBar(menuBar);
    }

    /**
     * Builds one menu item. Replaces four repeated construct/add/addActionListener
     * sequences in the original constructor.
     *
     * @param label    the text shown in the menu
     * @param mnemonic the keyboard mnemonic, from java.awt.event.KeyEvent
     * @param handler  the action to run when the item is selected
     * @return the configured menu item
     */
    private JMenuItem createMenuItem(String label, int mnemonic, ActionListener handler) {
        JMenuItem item = new JMenuItem(label);
        item.setMnemonic(mnemonic);
        item.addActionListener(handler);
        return item;
    }

    // ----- Menu actions -----

    /** Menu option 1: appends the current date and time to the text area. */
    private void printDateTime() {
        String now = LocalDateTime.now().format(TIMESTAMP_FORMAT);
        textArea.append(now + System.lineSeparator());
    }

    /**
     * Menu option 2: writes the text area contents to log.txt.
     *
     * The success message reports the absolute path, because a relative path is
     * written to whatever directory the program was launched from, which is not always
     * where the user expects to find it.
     */
    private void saveToLog() {
        if (textArea.getText().isEmpty()) {
            JOptionPane.showMessageDialog(this,
                    "There is nothing to save yet.",
                    "Empty Log", JOptionPane.WARNING_MESSAGE);
            return;
        }

        try (BufferedWriter writer = Files.newBufferedWriter(LOG_FILE, StandardCharsets.UTF_8)) {
            writer.write(textArea.getText());
            JOptionPane.showMessageDialog(this,
                    "Contents saved to " + LOG_FILE.toAbsolutePath());
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this,
                    "Error writing to file: " + ex.getMessage(),
                    "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    /**
     * Menu option 3: paints the window in this run's random green.
     *
     * The frame's content pane is not the only thing the user sees. A JFrame nests its
     * children several levels deep -- content pane, then JScrollPane, then the
     * JViewport the scroll pane manages, then the JTextArea inside it -- and the
     * innermost component is the one actually covering the pixels. Coloring only the
     * content pane leaves it hidden behind the children stacked on top of it.
     *
     * Rather than name each of those components individually, this walks the tree from
     * the content pane down. Anything added to the window later is then colored too,
     * with no change to this method.
     */
    private void applyGreenBackground() {
        if (randomGreenHue == null) {
            randomGreenHue = generateRandomGreenHue();
        }

        paintBackground(getContentPane(), randomGreenHue);
        repaint();
    }

    /**
     * Recursively applies a background color to a component and everything nested
     * inside it.
     *
     * A component is skipped if it is not opaque, since a transparent component does
     * not paint its background at all, so setOpaque(true) is set as the color is
     * applied. Scroll bars are left alone deliberately: they are children of the
     * scroll pane and would otherwise be recolored, which makes them harder to pick
     * out against the panel they scroll.
     *
     * The menu bar is unaffected because it is not part of the content pane. It
     * belongs to the frame's root pane, on a separate layer, which is why it keeps its
     * standard appearance without being excluded here.
     *
     * @param component the component to color, along with its descendants
     * @param color     the background color to apply
     */
    private void paintBackground(Component component, Color color) {
        if (component instanceof JScrollBar) {
            return;
        }

        component.setBackground(color);
        if (component instanceof JComponent) {
            ((JComponent) component).setOpaque(true);
        }

        if (component instanceof Container) {
            for (Component child : ((Container) component).getComponents()) {
                paintBackground(child, color);
            }
        }
    }

    /**
     * Generates a random shade of green in HSB color space. Hue is restricted to the
     * green band, while saturation and brightness stay high enough for the result to
     * read as green and to keep black text legible against it.
     *
     * @return a randomly chosen green
     */
    private Color generateRandomGreenHue() {
        float hue = randomInRange(MIN_HUE, MAX_HUE);
        float saturation = randomInRange(MIN_SATURATION, MAX_SATURATION);
        float brightness = randomInRange(MIN_BRIGHTNESS, MAX_BRIGHTNESS);
        return Color.getHSBColor(hue, saturation, brightness);
    }

    /**
     * @param min the inclusive lower bound
     * @param max the exclusive upper bound
     * @return a random float between min and max
     */
    private float randomInRange(float min, float max) {
        return min + random.nextFloat() * (max - min);
    }

    public static void main(String[] args) {
        // Swing components must be created and updated on the Event Dispatch Thread.
        SwingUtilities.invokeLater(() -> new MenuApp().setVisible(true));
    }
}

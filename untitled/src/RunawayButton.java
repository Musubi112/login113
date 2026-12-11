import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseEvent;
import java.util.Random;

public class RunawayButton extends JButton {
    private static final String[] TAUNTS = {
            "Не догонишь!", "Мимо!", "Ха-ха!", "Слишком медленно!",
            "Поймал? Нет!", "Неа :)", "Попробуй ещё!"
    };
    private static final Random RAND = new Random();

    private final Component area;
    private final int maxJumps; // <= 0 — вечно убегает и не сдаётся
    private final Runnable onCatch;
    private final boolean infinite;
    private int jumps = 0;
    private boolean isCaught = false;
    private boolean armed = false;
    private final Timer escapeTimer;
    private final Timer armTimer;

    private final Color normalColor = new Color(255, 215, 0);    // золотая
    private final Color panicColor = new Color(255, 50, 50);     // красная — паника
    private final Color surrenderColor = new Color(50, 205, 50); // зелёная — сдалась

    // graceMillis — сколько миллисекунд кнопка сидит смирно после запуска (или после postpone)
    public RunawayButton(String text, Component area, int maxJumps, int graceMillis, Runnable onCatch) {
        super(text);
        this.area = area;
        this.maxJumps = maxJumps;
        this.onCatch = onCatch;
        this.infinite = maxJumps <= 0;
        setBackground(normalColor);
        setForeground(Color.BLACK);
        setFont(new Font("Arial", Font.BOLD, 14));
        setOpaque(true);

        // Курсор ближе 40 пикселей — убегаем и краснеем от испуга
        Toolkit.getDefaultToolkit().addAWTEventListener(ev -> {
            if (ev instanceof MouseEvent && ev.getID() == MouseEvent.MOUSE_MOVED && armed && !isCaught) {
                MouseEvent me = (MouseEvent) ev;
                Point p = SwingUtilities.convertPoint(me.getComponent(), me.getPoint(), area);
                Rectangle r = getBounds();
                Point c = new Point(r.x + r.width / 2, r.y + r.height / 2);
                if (c.distance(p) < 40) {
                    escape();
                    setBackground(panicColor);
                    Timer calm = new Timer(150, e -> {
                        if (!isCaught) setBackground(normalColor);
                    });
                    calm.setRepeats(false);
                    calm.start();
                }
            }
        }, AWTEvent.MOUSE_MOTION_EVENT_MASK);

        escapeTimer = new Timer(1200, e -> {
            if (armed && !isCaught) escape();
        });

        armTimer = new Timer(graceMillis, e -> {
            armed = true;
            escapeTimer.start();
        });
        armTimer.setRepeats(false);
        armTimer.start();

        addActionListener(e -> {
            if (!infinite && !isCaught) {
                isCaught = true;
                escapeTimer.stop();
                setBackground(surrenderColor);
                setText("Ладно, сдаюсь");
            }
            if (onCatch != null) onCatch.run();
        });
    }

    // Продлевает спокойствие: пока пользователь печатает, кнопка не убегает
    public void postpone(int millis) {
        if (isCaught) return;
        armed = false;
        escapeTimer.stop();
        armTimer.stop();
        armTimer.setInitialDelay(millis);
        armTimer.restart();
    }

    private void escape() {
        if (!infinite && jumps >= maxJumps) { // обычный режим: устала — сдаётся
            isCaught = true;
            escapeTimer.stop();
            setBackground(surrenderColor);
            setText("Ладно, сдаюсь");
            return;
        }
        jumps++;
        int w = getWidth(), h = getHeight();
        int maxX = Math.max(1, area.getWidth() - w);
        int maxY = Math.max(1, area.getHeight() - h);
        setBounds(RAND.nextInt(maxX), RAND.nextInt(maxY), w, h);
        setText(TAUNTS[RAND.nextInt(TAUNTS.length)]);
    }
}

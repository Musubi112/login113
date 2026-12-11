import javax.swing.*;
import javax.swing.text.JTextComponent;
import java.awt.*;
import java.awt.event.*;
import java.util.ArrayList;
import java.util.List;

public class RegisterWindow extends JFrame {
    private static final double STAY_CHANCE = 0.65; // шанс, что буква при наборе останется в поле

    private final JTextField loginField = new JTextField();
    private final JPasswordField passwordField = new JPasswordField();
    private final JPasswordField confirmField = new JPasswordField();
    private final JFrame parent;
    private final LettersPanel lettersPanel = new LettersPanel();
    private RunawayButton registerBtn;

    public RegisterWindow(JFrame parent) {
        this.parent = parent;
        setTitle("Создание аккаунта");
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setSize(380, 300);
        setLocationRelativeTo(null);
        getContentPane().setLayout(null);

        JLabel loginLabel = new JLabel("Логин:");
        loginLabel.setBounds(15, 25, 130, 25);
        loginField.setBounds(150, 25, 210, 28);

        JLabel passLabel = new JLabel("Пароль:");
        passLabel.setBounds(15, 65, 130, 25);
        passwordField.setBounds(150, 65, 210, 28);

        JLabel confirmLabel = new JLabel("Повторите пароль:");
        confirmLabel.setBounds(15, 105, 130, 25);
        confirmField.setBounds(150, 105, 210, 28);

        add(loginLabel);
        add(loginField);
        add(passLabel);
        add(passwordField);
        add(confirmLabel);
        add(confirmField);

        // Кнопка мелкая, вечноубегающая (maxJumps = -1) и без отсрочки: бежит всегда
        registerBtn = new RunawayButton("Создать аккаунт", getContentPane(), -1, 0, this::doRegister);
        registerBtn.setBounds(125, 165, 130, 26);
        add(registerBtn);

        // Прозрачный слой, на котором падают буквы
        setGlassPane(lettersPanel);
        lettersPanel.setVisible(true);

        // Мышь проходит сквозь слой — кнопка и поля кликабельны
        MouseAdapter passThrough = new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e)  { dispatch(e); }
            @Override public void mouseReleased(MouseEvent e) { dispatch(e); }
            @Override public void mouseClicked(MouseEvent e)  { dispatch(e); }
            @Override public void mouseMoved(MouseEvent e)    { dispatch(e); }
            @Override public void mouseDragged(MouseEvent e)  { dispatch(e); }
        };
        lettersPanel.addMouseListener(passThrough);
        lettersPanel.addMouseMotionListener(passThrough);

        FieldKeyListener keyListener = new FieldKeyListener();
        loginField.addKeyListener(keyListener);
        passwordField.addKeyListener(keyListener);
        confirmField.addKeyListener(keyListener);
    }

    // Пересылает событие мыши сквозь стеклянную панель и следит за промахами
    private void dispatch(MouseEvent e) {
        Point p = SwingUtilities.convertPoint(lettersPanel, e.getPoint(), getContentPane());
        Component c = SwingUtilities.getDeepestComponentAt(getContentPane(), p.x, p.y);
        if (c == null) return;

        Point cp = SwingUtilities.convertPoint(lettersPanel, e.getPoint(), c);
        c.dispatchEvent(new MouseEvent(c, e.getID(), e.getWhen(), e.getModifiers(),
                cp.x, cp.y, e.getClickCount(), e.isPopupTrigger()));

        // Нажали мимо кнопки и мимо полей ввода — теряем букву из данных
        if (e.getID() == MouseEvent.MOUSE_PRESSED
                && c != registerBtn && !(c instanceof JTextComponent)) {
            miss();
        }
    }

    // Промах: из заполненного поля (сначала логин, потом пароли) отрывается последняя буква и падает
    private void miss() {
        JTextComponent field = null;
        if (!loginField.getText().isEmpty()) {
            field = loginField;
        } else if (passwordField.getPassword().length > 0) {
            field = passwordField;
        } else if (confirmField.getPassword().length > 0) {
            field = confirmField;
        }
        if (field == null) return; // все поля пусты — терять нечего

        String text = (field instanceof JPasswordField)
                ? new String(((JPasswordField) field).getPassword())
                : field.getText();
        char lost = text.charAt(text.length() - 1);
        field.setText(text.substring(0, text.length() - 1));

        // Буква отрывается там, где она стояла в поле
        FontMetrics fm = field.getFontMetrics(field.getFont());
        int x = fm.stringWidth(text) + 4;
        Point start = SwingUtilities.convertPoint(field, x, field.getHeight() / 2, lettersPanel);
        lettersPanel.addLetter(lost, start.x, start.y);
    }

    // Каждая буква: либо честно остаётся в поле, либо срывается и падает
    private class FieldKeyListener extends KeyAdapter {
        @Override
        public void keyTyped(KeyEvent e) {
            char c = e.getKeyChar();
            if (c < 32 || c == 127) return; // Enter, Backspace и прочее не падают

            JTextComponent field = (JTextComponent) e.getSource();

            // Бросаем кубик: повезло — буква фиксируется в поле как обычно
            if (Math.random() < STAY_CHANCE) {
                return; // не consume — Swing сам вставит символ
            }

            // Не повезло — букву съедаем из поля и роняем вниз
            e.consume();

            String text = (field instanceof JPasswordField)
                    ? new String(((JPasswordField) field).getPassword())
                    : field.getText();
            int caret = Math.min(field.getCaretPosition(), text.length());

            FontMetrics fm = field.getFontMetrics(field.getFont());
            int x = fm.stringWidth(text.substring(0, caret)) + 4;

            Point start = SwingUtilities.convertPoint(field, x, field.getHeight() / 2, lettersPanel);
            lettersPanel.addLetter(c, start.x, start.y);
        }
    }

    private void doRegister() {
        String login = loginField.getText().trim();
        String password = new String(passwordField.getPassword());
        String confirm = new String(confirmField.getPassword());

        if (login.isEmpty() || password.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Заполните все поля!", "Ошибка", JOptionPane.ERROR_MESSAGE);
            return;
        }
        if (!password.equals(confirm)) {
            JOptionPane.showMessageDialog(this, "Пароли не совпадают!", "Ошибка", JOptionPane.ERROR_MESSAGE);
            return;
        }
        if (password.length() < 4) {
            JOptionPane.showMessageDialog(this, "Пароль должен быть не короче 4 символов", "Ошибка", JOptionPane.ERROR_MESSAGE);
            return;
        }

        // Здесь сохраняй аккаунт: в список, файл или базу данных
        JOptionPane.showMessageDialog(this, "Аккаунт \"" + login + "\" создан!");
        parent.setVisible(true);
        dispose();
    }

    // Прозрачная панель с буквами: пульс на месте, потом падение и таяние
    private static class LettersPanel extends JPanel {
        private static final int HANG_TICKS = 10; // ~0,3 секунды буква «колеблется»
        private final List<FallingLetter> letters = new ArrayList<>();
        private final Timer timer = new Timer(30, e -> tick());

        LettersPanel() {
            setOpaque(false);
            timer.start();
        }

        void addLetter(char c, int x, int y) {
            letters.add(new FallingLetter(c, x, y));
            if (letters.size() > 60) letters.remove(0);
        }

        private void tick() {
            for (FallingLetter l : letters) l.step(getHeight());
            letters.removeIf(FallingLetter::isGone);
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g;
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            for (FallingLetter l : letters) {
                Composite old = g2.getComposite();
                g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, l.alpha));
                g2.setColor(l.color);
                g2.setFont(new Font("Monospaced", Font.BOLD, l.drawSize()));
                g2.drawString(String.valueOf(l.c), l.x, l.y);
                g2.setComposite(old);
            }
        }
    }

    private static class FallingLetter {
        static final float FADE = 0.05f;
        final char c;
        final int x;
        final int baseSize;
        final int speed;
        final Color color;
        int y;
        int life = 0;
        float alpha = 1.0f;

        FallingLetter(char c, int x, int y) {
            this.c = c;
            this.x = x;
            this.y = y;
            this.baseSize = 14 + (int) (Math.random() * 14);
            this.speed = 2 + (int) (Math.random() * 4);
            this.color = new Color(80, 80, 80);
        }

        void step(int panelHeight) {
            life++;
            if (life <= LettersPanel.HANG_TICKS) {
                y += (life % 2 == 0) ? 1 : -1; // фаза колебания: дрожит на месте
            } else {
                y += speed;   // фаза падения
                alpha -= FADE;
            }
        }

        int drawSize() {
            if (life <= LettersPanel.HANG_TICKS) {
                return baseSize + ((life % 2 == 0) ? 2 : -2);
            }
            return baseSize;
        }

        boolean isGone() {
            return (y < -50) || (alpha <= 0);
        }
    }
}

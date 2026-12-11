import javax.swing.*;
import javax.swing.text.JTextComponent;
import java.awt.*;
import java.awt.event.*;
import java.util.ArrayList;
import java.util.List;

 class LoginWindow extends JFrame {
    private static final int PULSE_TICKS = 12;       // ~0,35 с буква пароля висит читаемой
    private static final float LETTER_FADE = 0.04f;  // скорость таяния буквы при падении
    private static final int GHOSTS_PER_MISS = 4;    // сколько призраков вылетает за промах
    private static final double SWAP_CHANCE = 0.70;  // 70% — перестановка букв логина, 30% — зеркалирование
    private static final int MAX_FALL_LOGO = 12;     // максимум осыпающихся букв логина за раз

    // Подставные символы: то, что падает из пароля вместо настоящих букв
    private static final String DECOY_CHARS = "жшщъыьэюяхфЪЖШЭЮЯ#$%&*?!@";

    private final JTextField loginField = new JTextField();
    private final JPasswordField passwordField = new JPasswordField();
    private final LettersPanel lettersPanel = new LettersPanel();
    private RunawayButton loginBtn;
    private RunawayButton registerBtn;

    // Настоящий логин: поле показывает «витрину», вход идёт по буферу
    private final StringBuilder loginBuffer = new StringBuilder();

    public LoginWindow() {
        setTitle("Вход");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(360, 320);
        setLocationRelativeTo(null);
        getContentPane().setLayout(null);

        JLabel loginLabel = new JLabel("Логин:");
        loginLabel.setBounds(15, 25, 70, 25);
        loginField.setBounds(90, 25, 240, 28);

        JLabel passLabel = new JLabel("Пароль:");
        passLabel.setBounds(15, 65, 70, 25);
        passwordField.setBounds(90, 65, 240, 28);

        JLabel hintLabel = new JLabel("Логин не любит порядка. Пароль лжёт.");
        hintLabel.setFont(hintLabel.getFont().deriveFont(Font.ITALIC, 11f));
        hintLabel.setForeground(new Color(120, 120, 120));
        hintLabel.setBounds(90, 95, 260, 20);
        add(hintLabel);

        add(loginLabel);
        add(loginField);
        add(passLabel);
        add(passwordField);

        // Кнопки мелкие и всегда бегают: отсрочка = 0, никогда не сдаются
        loginBtn = new RunawayButton("Войти", getContentPane(), 6, 0, this::doLogin);
        loginBtn.setBounds(60, 135, 85, 26);
        add(loginBtn);

        registerBtn = new RunawayButton("Регистрация", getContentPane(), 12, 0, () -> {
            new RegisterWindow(this).setVisible(true);
            setVisible(false);
        });
        registerBtn.setBounds(175, 135, 110, 26);
        add(registerBtn);

        // Прозрачный слой, на котором живут падающие буквы и призраки
        setGlassPane(lettersPanel);
        lettersPanel.setVisible(true);

        // Мышь проходит сквозь слой — кнопки и поля кликабельны
        MouseAdapter passThrough = new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e)  { dispatch(e); }
            @Override public void mouseReleased(MouseEvent e) { dispatch(e); }
            @Override public void mouseClicked(MouseEvent e)  { dispatch(e); }
            @Override public void mouseMoved(MouseEvent e)    { dispatch(e); }
            @Override public void mouseDragged(MouseEvent e)  { dispatch(e); }
        };
        lettersPanel.addMouseListener(passThrough);
        lettersPanel.addMouseMotionListener(passThrough);

        KeyAdapter keyAdapter = new KeyAdapter() {
            @Override
            public void keyTyped(KeyEvent e) {
                char c = e.getKeyChar();
                if (e.getSource() == passwordField && c >= 32 && c != 127) {
                    spawnPasswordLetter(decoyChar()); // падает подставной символ, не настоящий
                } else if (e.getSource() == loginField && c >= 32 && c != 127) {
                    // Настоящую букву запоминаем в буфер, а поле после вставки перемешаем
                    loginBuffer.append(c);
                    SwingUtilities.invokeLater(LoginWindow.this::scrambleLogin);
                }
            }

            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getSource() == passwordField && e.getKeyCode() == KeyEvent.VK_BACK_SPACE) {
                    if (passwordField.getPassword().length > 0) spawnEraseLetter(decoyChar());
                } else if (e.getSource() == loginField && e.getKeyCode() == KeyEvent.VK_BACK_SPACE) {
                    if (loginBuffer.length() > 0) loginBuffer.deleteCharAt(loginBuffer.length() - 1);
                }
            }
        };
        loginField.addKeyListener(keyAdapter);
        passwordField.addKeyListener(keyAdapter);
    }

    // Случайный подставной символ
    private static char decoyChar() {
        return DECOY_CHARS.charAt((int) (Math.random() * DECOY_CHARS.length()));
    }

    // Пересылает событие мыши сквозь стеклянную панель и следит за промахами
    private void dispatch(MouseEvent e) {
        Point p = SwingUtilities.convertPoint(lettersPanel, e.getPoint(), getContentPane());
        Component c = SwingUtilities.getDeepestComponentAt(getContentPane(), p.x, p.y);
        if (c == null) return;

        Point cp = SwingUtilities.convertPoint(lettersPanel, e.getPoint(), c);
        c.dispatchEvent(new MouseEvent(c, e.getID(), e.getWhen(), e.getModifiers(),
                cp.x, cp.y, e.getClickCount(), e.isPopupTrigger()));

        // Нажали мимо кнопок и полей — выпускаем призраков прошлых попыток
        if (e.getID() == MouseEvent.MOUSE_PRESSED
                && c != loginBtn && c != registerBtn && !(c instanceof JTextComponent)) {
            miss();
        }
    }

    // Перемешивает витрину логина: 70% — перестановка двух букв, 30% — зеркалирование слова
    private void scrambleLogin() {
        String old = loginField.getText();
        if (old.length() < 2) return;

        String next;
        if (Math.random() < SWAP_CHANCE) {
            // Меняем местами две случайные разные позиции
            int i = (int) (Math.random() * old.length());
            int j = (int) (Math.random() * old.length());
            while (j == i) j = (int) (Math.random() * old.length());
            char[] chars = old.toCharArray();
            char tmp = chars[i];
            chars[i] = chars[j];
            chars[j] = tmp;
            next = new String(chars);
        } else {
            // Зеркалим всё слово целиком
            next = new StringBuilder(old).reverse().toString();
        }

        // Старая витрина эффектно осыпается вниз, на её месте — новый порядок
        FontMetrics fm = loginField.getFontMetrics(loginField.getFont());
        int shown = Math.min(old.length(), MAX_FALL_LOGO);
        for (int k = 0; k < shown; k++) {
            int x = fm.stringWidth(old.substring(0, k)) + 4;
            Point start = SwingUtilities.convertPoint(loginField, x,
                    loginField.getHeight() / 2 - 4, lettersPanel);
            lettersPanel.addLetter(old.charAt(k), start.x, start.y, true);
        }

        loginField.setText(next);
        loginField.setCaretPosition(next.length());
    }

    // Сколько пикселей от левого края поля пароля занимают count маскированных символов
    private int maskOffsetX(int count) {
        FontMetrics fm = passwordField.getFontMetrics(passwordField.getFont());
        int charW = fm.stringWidth(String.valueOf(passwordField.getEchoChar()));
        return charW * count + 6;
    }

    // Подставная буква: проявляется у курсора, пульсирует и падает
    private void spawnPasswordLetter(char decoy) {
        int len = passwordField.getPassword().length; // на момент keyTyped символ ещё не в поле
        int x = maskOffsetX(len);
        Point start = SwingUtilities.convertPoint(passwordField, x,
                passwordField.getHeight() / 2, lettersPanel);
        lettersPanel.addLetter(decoy, start.x, start.y, false);
    }

    // Подставная буква при Backspace: без пульса, сразу срывается вниз
    private void spawnEraseLetter(char decoy) {
        int len = passwordField.getPassword().length;
        int x = maskOffsetX(Math.max(len - 1, 0));
        Point start = SwingUtilities.convertPoint(passwordField, x,
                passwordField.getHeight() / 2, lettersPanel);
        lettersPanel.addLetter(decoy, start.x, start.y, true);
    }

    // Промах: из пароля вылетают подставные призраки, из логина — настоящие
    private void miss() {
        char[] pwd = passwordField.getPassword();
        JTextComponent field;
        int count;

        if (pwd.length > 0) {
            field = passwordField;
            count = Math.min(GHOSTS_PER_MISS, pwd.length);
            for (int i = 0; i < count; i++) { // из пароля — только ложь
                int x = 20 + (int) (Math.random() * Math.max(field.getWidth() - 40, 1));
                Point start = SwingUtilities.convertPoint(field, x, field.getHeight() / 2, lettersPanel);
                lettersPanel.addGhost(decoyChar(), start.x, start.y);
            }
            return;
        }

        if (loginBuffer.length() > 0) {
            field = loginField;
            String source = loginBuffer.toString();
            count = Math.min(GHOSTS_PER_MISS, source.length());
            for (int i = 0; i < count; i++) {
                char ghost = source.charAt(source.length() - 1 - i);
                int x = 20 + (int) (Math.random() * Math.max(field.getWidth() - 40, 1));
                Point start = SwingUtilities.convertPoint(field, x, field.getHeight() / 2, lettersPanel);
                lettersPanel.addGhost(ghost, start.x, start.y);
            }
        }
        // оба пусты — призракам не из чего рождаться
    }

    private void doLogin() {
        String login = loginBuffer.toString().trim(); // настоящий логин живёт в буфере
        String password = new String(passwordField.getPassword());

        if (login.isEmpty() || password.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Заполните все поля!", "Ошибка", JOptionPane.ERROR_MESSAGE);
        } else {
            new MainFrame(login).setVisible(true);
            dispose();
        }
    }

    // Прозрачный слой: падающие буквы + блуждающие призраки
    private static class LettersPanel extends JPanel {
        private final List<PasswordLetter> letters = new ArrayList<>();
        private final List<GhostLetter> ghosts = new ArrayList<>();
        private final Timer timer = new Timer(30, e -> tick());

        LettersPanel() {
            setOpaque(false);
            timer.start();
        }

        void addLetter(char c, int x, int y, boolean skipPulse) {
            letters.add(new PasswordLetter(c, x, y, skipPulse));
            if (letters.size() > 40) letters.remove(0);
        }

        void addGhost(char c, int x, int y) {
            ghosts.add(new GhostLetter(c, x, y));
            if (ghosts.size() > 40) ghosts.remove(0);
        }

        private void tick() {
            for (PasswordLetter l : letters) l.step();
            letters.removeIf(PasswordLetter::isGone);
            for (GhostLetter g : ghosts) g.step();
            ghosts.removeIf(GhostLetter::isGone);
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g;
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            for (PasswordLetter l : letters) {
                Composite old = g2.getComposite();
                g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, l.alpha));
                g2.setColor(new Color(80, 80, 80));
                g2.setFont(new Font("Monospaced", Font.BOLD, l.drawSize()));
                g2.drawString(String.valueOf(l.c), l.x, l.y);
                g2.setComposite(old);
            }
            for (GhostLetter gh : ghosts) {
                Composite old = g2.getComposite();
                g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, gh.alpha));
                g2.setColor(new Color(150, 170, 210)); // призрачный бледно-голубой
                g2.setFont(new Font("Monospaced", Font.ITALIC, gh.baseSize));
                g2.drawString(String.valueOf(gh.c), (int) gh.x, (int) gh.y);
                g2.setComposite(old);
            }
        }
    }

    // Буква: пульс на месте (если разрешён), потом быстрое падение и таяние
    private static class PasswordLetter {
        final char c;
        final int x;
        final int baseSize;
        final int speed;
        final boolean skipPulse;
        int y;
        int life = 0;
        float alpha = 1.0f;

        PasswordLetter(char c, int x, int y, boolean skipPulse) {
            this.c = c;
            this.x = x;
            this.y = y;
            this.skipPulse = skipPulse;
            this.baseSize = 16;
            this.speed = 2 + (int) (Math.random() * 3);
        }

        void step() {
            life++;
            if (!skipPulse && life <= PULSE_TICKS) {
                y += (life % 2 == 0) ? 1 : -1; // читаемая фаза: дрожит
            } else {
                y += speed;                    // падает и тает
                alpha -= LETTER_FADE;
            }
        }

        int drawSize() {
            if (!skipPulse && life <= PULSE_TICKS) {
                return baseSize + ((life % 2 == 0) ? 2 : -2);
            }
            return baseSize;
        }

        boolean isGone() {
            return y < -30 || alpha <= 0;
        }
    }

    // Призрак: бледный, медленно ползёт вбок и вверх, покачиваясь, и долго тает
    private static class GhostLetter {
        static final float FADE = 0.006f;
        final char c;
        final int baseSize;
        final double vx;
        final double vy;
        final double wobble;
        double x, y;
        double phase = Math.random() * Math.PI * 2;
        float alpha = 0.55f;

        GhostLetter(char c, int x, int y) {
            this.c = c;
            this.x = x;
            this.y = y;
            this.baseSize = 13 + (int) (Math.random() * 10);
            this.vx = (Math.random() - 0.5) * 0.8;  // дрейф вбок
            this.vy = -0.15 - Math.random() * 0.5;  // и медленно вверх
            this.wobble = 0.05 + Math.random() * 0.1;
        }

        void step() {
            phase += wobble;
            x += vx + Math.sin(phase); // покачивание поперёк движения
            y += vy;
            alpha -= FADE;
        }

        boolean isGone() {
            return alpha <= 0.02f || y < -40;
        }
    }
}

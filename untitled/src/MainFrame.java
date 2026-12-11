import javax.swing.*;

public class MainFrame extends JFrame {
    public MainFrame(String login) {
        setTitle("Главная");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(400, 250);
        setLocationRelativeTo(null);
        add(new JLabel("Вы вошли как: " + login, SwingConstants.CENTER));
        setVisible(true);
    }


}

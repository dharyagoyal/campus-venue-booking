package com.campusbooking.ui;

import com.campusbooking.model.User;
import com.campusbooking.util.BackgroundTaskTracker;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.HashMap;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.WindowConstants;

/**
 * Shared dashboard window layout with a header, sidebar navigation, and CardLayout content area.
 */
public abstract class BaseDashboardFrame extends JFrame {

    protected final User currentUser;
    private final Runnable onFinalExit;

    private final CardLayout cardLayout = new CardLayout();
    private final JPanel contentPanel = new JPanel(cardLayout);
    private final JPanel sidebarPanel = new JPanel();
    private final JPanel headerRightPanel = new JPanel();
    private final Map<String, BaseScreenPanel> screensByName = new HashMap<>();

    protected BaseDashboardFrame(User currentUser, Runnable onFinalExit) {
        super("Campus Venue & Event Booking — " + currentUser.getDashboardTitle());
        this.currentUser = currentUser;
        this.onFinalExit = onFinalExit;

        setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                handleWindowClose();
            }
        });

        initShell();
        Rectangle usable = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        int width = Math.min(1200, usable.width);
        int height = Math.min(750, usable.height);
        setSize(width, height);
        setMinimumSize(new Dimension(Math.min(820, usable.width), Math.min(540, usable.height)));
        setLocationRelativeTo(null);
    }

    private void initShell() {
        JPanel root = new JPanel(new BorderLayout());

        // Header bar
        JPanel header = new JPanel(new BorderLayout(12, 0));
        header.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, new Color(220, 220, 220)),
                BorderFactory.createEmptyBorder(12, 16, 12, 16)));

        JLabel userInfo = new JLabel(
                currentUser.getDashboardTitle() + "  |  " + currentUser.getName()
                        + " (" + currentUser.getRole() + ")");
        userInfo.setFont(userInfo.getFont().deriveFont(Font.BOLD, 14f));
        header.add(userInfo, BorderLayout.WEST);

        headerRightPanel.setLayout(new BoxLayout(headerRightPanel, BoxLayout.X_AXIS));
        JButton logoutButton = new JButton("Log Out");
        logoutButton.addActionListener(e -> handleLogout());
        headerRightPanel.add(logoutButton);
        header.add(headerRightPanel, BorderLayout.EAST);

        root.add(header, BorderLayout.NORTH);

        // Sidebar
        sidebarPanel.setLayout(new BoxLayout(sidebarPanel, BoxLayout.Y_AXIS));
        sidebarPanel.setPreferredSize(new Dimension(210, 0));
        sidebarPanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 0, 1, new Color(220, 220, 220)),
                BorderFactory.createEmptyBorder(16, 12, 16, 12)));
        root.add(sidebarPanel, BorderLayout.WEST);

        // Main content area
        contentPanel.setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));
        root.add(contentPanel, BorderLayout.CENTER);

        setContentPane(root);
    }

    protected void addHeaderWidget(JComponent component) {
        headerRightPanel.add(component, 0);
        headerRightPanel.add(Box.createHorizontalStrut(12), 1);
    }

    protected void addNavItem(String cardName, String buttonLabel, BaseScreenPanel panel) {
        screensByName.put(cardName, panel);
        contentPanel.add(panel, cardName);

        JButton navButton = new JButton(buttonLabel);
        navButton.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        navButton.setHorizontalAlignment(SwingConstants.LEFT);
        navButton.addActionListener(e -> showCard(cardName));

        sidebarPanel.add(navButton);
        sidebarPanel.add(Box.createVerticalStrut(8));
    }

    protected void showCard(String cardName) {
        cardLayout.show(contentPanel, cardName);
        BaseScreenPanel panel = screensByName.get(cardName);
        if (panel != null) {
            panel.refreshData();
        }
    }

    protected void stopWorkersAsync() {
        // Default no-op
    }

    protected void stopWorkersBlocking() {
        // Default no-op
    }

    private void deactivateScreens() {
        for (BaseScreenPanel panel : screensByName.values()) {
            panel.deactivate();
        }
    }

    private void handleLogout() {
        deactivateScreens();
        stopWorkersAsync();
        dispose();
        new LoginFrame(onFinalExit).setVisible(true);
    }

    private void handleWindowClose() {
        BackgroundTaskTracker.getInstance().beginShutdown();
        deactivateScreens();
        dispose();
        new Thread(() -> {
            BackgroundTaskTracker.getInstance().beginShutdownAndAwait();
            stopWorkersBlocking();
            onFinalExit.run();
        }, "AppShutdown").start();
    }
}
